use laravel::auth::{Authenticate, Authenticated};
use laravel::db;
use laravel::prelude::*;
use laravel::validation::{Valid, Validate};
use serde::Deserialize;
use serde_json::{Value, json};

use super::auth::BearerSessions;
use super::envelope::ApiResponse;
use crate::models::User;

pub(super) fn routes(route: &mut Router) {
    route.get("/categories", categories);
    route.get("/banners", banners);
    route.prefix("/books").group(|route| {
        route.get("/", async |Query(filters): Query<Filters>| {
            list(filters, "all", None).await
        });
        route.get("/featured", async |Query(filters): Query<Filters>| {
            list(filters, "featured", None).await
        });
        route.get("/trending", async |Query(filters): Query<Filters>| {
            list(filters, "trending", None).await
        });
        route.get("/search", search);
        route.get("/search/suggestions", suggestions);
        route.get("/{id}", detail);
        route.get(
            "/{id}/similar",
            async |Params(id): Params<String>, Query(filters): Query<Filters>| list(filters, "similar", Some(id)).await,
        );
        route.get("/{id}/summary", summary);
        route.get("/{id}/reviews", reviews);
        route
            .post("/{id}/reviews", review)
            .middleware(Authenticate::via::<BearerSessions>());
        route
            .post("/scan", scan)
            .middleware(Authenticate::via::<BearerSessions>());
    });
}

#[laravel::query]
struct Filters {
    category: Option<String>,
    format: Option<String>,
    status: Option<String>,
    sort: Option<String>,
    order: Option<String>,
    q: Option<String>,
    limit: Option<i64>,
    offset: Option<i64>,
}

#[laravel::query]
struct Search {
    q: Option<String>,
}

#[laravel::query]
pub(super) struct Page {
    pub(super) limit: Option<i64>,
    pub(super) offset: Option<i64>,
}

impl Page {
    pub(super) fn bounds(self) -> (i64, i64) {
        (
            self.limit.unwrap_or(20).clamp(1, 100),
            self.offset.unwrap_or_default().max(0),
        )
    }
}

async fn search(Query(filters): Query<Filters>) -> laravel::Result<ApiResponse> {
    if query_text(filters.q.as_deref()).is_none() {
        return Ok(ApiResponse::error("INVALID_REQUEST", "Search query is required"));
    }
    list(filters, "search", None).await
}

async fn list(filters: Filters, mode: &str, similar: Option<String>) -> laravel::Result<ApiResponse> {
    let (limit, offset) = Page {
        limit: filters.limit,
        offset: filters.offset,
    }
    .bounds();
    let row = db::default_connection()?
        .query(
            "WITH filtered AS (
                 SELECT item, b.created_at, b.title, b.rating, b.rating_count,
                        CASE WHEN $7 = 'title' THEN lower(b.title)
                             WHEN $7 = 'author' THEN lower(b.author) END AS alphabetical,
                        CASE WHEN $7 = 'rating' THEN b.rating
                             WHEN $7 = 'rating_count' THEN b.rating_count END AS numeric_rank
                 FROM books b JOIN book_list_items item USING (id)
                 WHERE ($1::text IS NULL OR EXISTS (
                           SELECT 1 FROM book_categories c JOIN categories category ON category.id = c.category_id
                           WHERE c.book_id = b.id AND (category.id = $1 OR lower(category.name) = lower($1))))
                   AND ($2::text IS NULL OR $2 = ANY(b.formats))
                   AND ($3::text IS NULL OR $3 = b.status)
                   AND ($4::text IS NULL OR strpos(lower(b.title), lower($4)) > 0
                        OR strpos(lower(b.author), lower($4)) > 0 OR strpos(lower(b.isbn), lower($4)) > 0)
                   AND CASE $5
                         WHEN 'featured' THEN b.is_featured
                         WHEN 'trending' THEN b.is_trending
                         WHEN 'similar' THEN b.id <> $6 AND EXISTS (
                             SELECT 1 FROM book_categories own JOIN book_categories candidate USING (category_id)
                             WHERE own.book_id = $6 AND candidate.book_id = b.id)
                         ELSE true END
             ), page AS (
                 SELECT item FROM filtered
                 ORDER BY CASE WHEN $8 THEN alphabetical END ASC,
                          CASE WHEN NOT $8 THEN alphabetical END DESC,
                          CASE WHEN $8 THEN numeric_rank END ASC,
                          CASE WHEN NOT $8 THEN numeric_rank END DESC,
                          CASE WHEN $5 IN ('trending', 'search') THEN rating END DESC,
                          CASE WHEN $8 THEN created_at END ASC, created_at DESC, (item).id
                 LIMIT $9 OFFSET $10
             )
             SELECT (SELECT count(*) FROM filtered) AS total,
                    COALESCE((SELECT jsonb_agg(item) FROM page), '[]'::jsonb) AS data",
        )
        .bind(query_text(filters.category.as_deref()))
        .bind(query_text(filters.format.as_deref()).map(str::to_ascii_lowercase))
        .bind(query_text(filters.status.as_deref()))
        .bind(query_text(filters.q.as_deref()))
        .bind(mode)
        .bind(similar)
        .bind(filters.sort)
        .bind(filters.order.is_some_and(|order| order.eq_ignore_ascii_case("asc")))
        .bind(limit)
        .bind(offset)
        .select_one()
        .await?
        .expect("aggregate query always returns a row");
    page_response(row, limit, offset)
}

pub(super) fn query_text(value: Option<&str>) -> Option<&str> {
    value.map(str::trim).filter(|value| !value.is_empty())
}

pub(super) fn page_response(row: db::Row, limit: i64, offset: i64) -> laravel::Result<ApiResponse> {
    Ok(ApiResponse::with_meta(
        row.try_get("data")?,
        json!({"total": row.try_get::<i64>("total")?, "limit": limit, "offset": offset}),
    ))
}

pub(super) async fn list_json(query: db::Query<'_>) -> laravel::Result<ApiResponse> {
    let rows = query.select().await?;
    let data = rows
        .iter()
        .map(|row| row.try_get("data"))
        .collect::<laravel::Result<Vec<Value>>>()?;
    Ok(ApiResponse::success(Value::Array(data)))
}

pub(super) async fn one_json(query: db::Query<'_>, missing: &str) -> laravel::Result<ApiResponse> {
    match query.select_one().await? {
        Some(row) => Ok(ApiResponse::success(row.try_get::<Value>("data")?)),
        None => Ok(ApiResponse::error("NOT_FOUND", missing)),
    }
}

async fn suggestions(Query(search): Query<Search>) -> laravel::Result<ApiResponse> {
    let Some(q) = query_text(search.q.as_deref()) else {
        return Ok(ApiResponse::success(json!([])));
    };
    list_json(
        db::default_connection()?
            .query(
                "SELECT to_jsonb(item) AS data FROM book_list_items item JOIN books b USING (id)
             WHERE strpos(lower(b.title), lower($1)) > 0 OR strpos(lower(b.author), lower($1)) > 0
                OR strpos(lower(b.isbn), lower($1)) > 0 ORDER BY b.rating DESC, b.created_at DESC, b.id LIMIT 5",
            )
            .bind(q),
    )
    .await
}

async fn detail(Params(id): Params<String>) -> laravel::Result<ApiResponse> {
    one_json(
        db::default_connection()?
            .query(
                "SELECT to_jsonb(b) - ARRAY['pdf_key', 'audio_key', 'is_featured', 'is_trending']
                    || jsonb_build_object('categories', COALESCE((
                        SELECT jsonb_agg(to_jsonb(c) ORDER BY c.name, c.id) FROM categories c
                        JOIN book_categories bc ON bc.category_id = c.id WHERE bc.book_id = b.id
                    ), '[]'::jsonb)) AS data
             FROM books b WHERE b.id = $1",
            )
            .bind(id),
        "Book not found",
    )
    .await
}

async fn summary(Params(id): Params<String>) -> laravel::Result<ApiResponse> {
    one_json(
        db::default_connection()?.query(
            "SELECT jsonb_build_object('id', id, 'title', title, 'summary', summary, 'key_points', key_points) AS data
             FROM books WHERE id = $1",
        ).bind(id), "Book not found",
    ).await
}

async fn categories() -> laravel::Result<ApiResponse> {
    list_json(db::default_connection()?.query(
        "SELECT to_jsonb(c) || jsonb_build_object('book_count', count(bc.book_id)) AS data
         FROM categories c LEFT JOIN book_categories bc ON bc.category_id = c.id GROUP BY c.id ORDER BY c.name, c.id",
    ))
    .await
}

async fn banners() -> laravel::Result<ApiResponse> {
    list_json(
        db::default_connection()?.query(
            "SELECT to_jsonb(b) - 'is_active' AS data FROM banners b WHERE is_active ORDER BY display_order, id",
        ),
    )
    .await
}

async fn reviews(Params(id): Params<String>, Query(page): Query<Page>) -> laravel::Result<ApiResponse> {
    let (limit, offset) = page.bounds();
    let row = db::default_connection()?
        .query(
            "SELECT (SELECT count(*) FROM reviews WHERE book_id = $1) AS total,
                    COALESCE((SELECT jsonb_agg(page) FROM (
                        SELECT * FROM review_responses WHERE book_id = $1 ORDER BY created_at DESC, id
                        LIMIT $2 OFFSET $3
                    ) page), '[]'::jsonb) AS data",
        )
        .bind(id)
        .bind(limit)
        .bind(offset)
        .select_one()
        .await?
        .expect("aggregate query always returns a row");
    page_response(row, limit, offset)
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct ReviewInput {
    #[validate(required, between(1, 5))]
    rating: i32,
    #[validate(max_length(4000))]
    content: Option<String>,
}

async fn review(
    Authenticated(user): Authenticated<User>,
    Params(id): Params<String>,
    Valid(input): Valid<ReviewInput>,
) -> laravel::Result<ApiResponse> {
    db::transaction(async move |tx| {
        if tx
            .query("SELECT id FROM books WHERE id = $1 FOR UPDATE")
            .bind(&id)
            .select_one()
            .await?
            .is_none()
        {
            return Ok(ApiResponse::error("NOT_FOUND", "Book not found"));
        }
        let created = tx
            .query(
                "INSERT INTO reviews (book_id, user_id, rating, content) VALUES ($1, $2, $3, $4)
             ON CONFLICT (book_id, user_id) DO NOTHING RETURNING id",
            )
            .bind(&id)
            .bind(user.id as i64)
            .bind(input.rating)
            .bind(input.content)
            .select_one()
            .await?;
        let Some(created) = created else {
            return Ok(ApiResponse::error(
                "INVALID_REQUEST",
                "You have already reviewed this book",
            ));
        };
        tx.query(
            "UPDATE books SET rating = (SELECT avg(rating) FROM reviews WHERE book_id = $1),
                    rating_count = (SELECT count(*) FROM reviews WHERE book_id = $1), updated_at = now()
             WHERE id = $1",
        )
        .bind(id)
        .statement()
        .await?;
        one_json(
            tx.query("SELECT to_jsonb(r) AS data FROM review_responses r WHERE id = $1")
                .bind(created.try_get::<String>("id")?),
            "Review not found",
        )
        .await
    })
    .await
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct Scan {
    #[validate(required, max_length(100))]
    code: String,
}

async fn scan(Valid(input): Valid<Scan>) -> laravel::Result<ApiResponse> {
    one_json(
        db::default_connection()?
            .query(
                "SELECT jsonb_build_object('book_id', b.id, 'book_title', b.title, 'book_author', b.author,
                    'cover_url', b.cover_url, 'copy_id', c.id, 'copy_code', c.copy_code, 'format', c.format,
                    'status', c.status, 'location', c.location) AS data
             FROM book_copies c JOIN books b ON b.id = c.book_id WHERE c.copy_code = $1",
            )
            .bind(input.code),
        "Invalid scan code",
    )
    .await
}
