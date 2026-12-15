mod reading;

use laravel::auth::{Authenticate, Authenticated};
use laravel::db;
use laravel::prelude::*;
use laravel::validation::{Sometimes, Valid, Validate};
use serde::Deserialize;
use serde_json::{Value, json};

use super::auth::BearerSessions;
use super::catalog::{list_json, one_json, page_response, query_text};
use super::envelope::ApiResponse;
use crate::models::User;

pub(super) fn routes(route: &mut Router) {
    route
        .prefix("/users")
        .middleware(Authenticate::via::<BearerSessions>())
        .group(|route| {
            route.get("/profile", profile);
            route.patch("/profile", update_profile);
            route.get("/library", library);
            route.post("/library/{book_id}", add_shelf);
            route.put("/library/{book_id}", replace_shelves);
            route.delete("/library/{book_id}", remove_shelf);
            route.post("/devices", register_device);
            route.delete("/devices/{id}", unregister_device);
            reading::routes(route);
        });
}

const PROFILE: &str =
    "WITH active_days AS (
        SELECT date, date - (row_number() OVER (ORDER BY date))::integer AS streak
        FROM reading_stats WHERE user_id = $1 AND date <= CURRENT_DATE
        AND (pages_read > 0 OR reading_time_minutes > 0 OR books_completed > 0)
     ), streaks AS (SELECT count(*) AS length, max(date) AS last_day FROM active_days GROUP BY streak)
     SELECT jsonb_build_object(
        'id', public_id, 'first_name', first_name, 'last_name', last_name,
        'email', email, 'avatar_url', avatar_url, 'tier', tier, 'bio', bio, 'phone', phone,
        'favorite_genres', favorite_genres, 'join_date', created_at::date,
        'books_read', COALESCE((SELECT sum(books_completed) FROM reading_stats WHERE user_id = $1), 0),
        'total_reading_time_minutes', COALESCE((SELECT sum(reading_time_minutes) FROM reading_stats WHERE user_id = $1), 0),
        'longest_streak', COALESCE((SELECT max(length) FROM streaks), 0),
        'current_streak', COALESCE((SELECT length FROM streaks WHERE last_day >= CURRENT_DATE - 1
                                   ORDER BY last_day DESC LIMIT 1), 0)
     ) AS data FROM users WHERE id = $1";

async fn profile(Authenticated(user): Authenticated<User>) -> laravel::Result<ApiResponse> {
    one_json(
        db::default_connection()?.query(PROFILE).bind(user.id as i64),
        "User not found",
    )
    .await
}

#[laravel::input]
#[validate(authenticated)]
struct ProfileInput {
    #[serde(alias = "firstName")]
    #[validate(max_length(100))]
    first_name: Option<String>,
    #[serde(alias = "lastName")]
    #[validate(max_length(100))]
    last_name: Option<String>,
    #[validate(max_length(4000))]
    bio: Sometimes<Option<String>>,
    #[validate(max_length(50))]
    phone: Sometimes<Option<String>>,
    #[serde(alias = "favoriteGenres")]
    #[validate(max_items(50))]
    favorite_genres: Option<Vec<String>>,
}

async fn update_profile(
    Authenticated(user): Authenticated<User>,
    Valid(input): Valid<ProfileInput>,
) -> laravel::Result<ApiResponse> {
    let favorite_genres = input.favorite_genres.map(|genres| json!(genres));
    db::transaction(async move |tx| {
        tx.query(
            "UPDATE users SET first_name = COALESCE($2, first_name), last_name = COALESCE($3, last_name),
                name = concat_ws(' ', COALESCE($2, first_name), COALESCE($3, last_name)),
                bio = CASE WHEN $4 THEN bio ELSE $5 END,
                phone = CASE WHEN $6 THEN phone ELSE $7 END,
                favorite_genres = COALESCE($8, favorite_genres), updated_at = now() WHERE id = $1",
        )
        .bind(user.id as i64)
        .bind(input.first_name)
        .bind(input.last_name)
        .bind(input.bio.is_missing())
        .bind(input.bio.present().and_then(Option::as_deref))
        .bind(input.phone.is_missing())
        .bind(input.phone.present().and_then(Option::as_deref))
        .bind(favorite_genres)
        .statement()
        .await?;
        one_json(tx.query(PROFILE).bind(user.id as i64), "User not found").await
    })
    .await
}

#[laravel::query]
struct LibraryFilter {
    #[serde(alias = "shelfType")]
    shelf_type: Option<String>,
    limit: Option<i64>,
    offset: Option<i64>,
}

async fn library(
    Authenticated(user): Authenticated<User>,
    Query(filter): Query<LibraryFilter>,
) -> laravel::Result<ApiResponse> {
    let limit = filter.limit.unwrap_or(20).clamp(1, 100);
    let offset = filter.offset.unwrap_or_default().max(0);
    let result = db::default_connection()?
        .query(
            "WITH filtered AS (SELECT * FROM library_responses WHERE user_id = $1
                           AND ($2::text IS NULL OR shelf_type = $2)),
              page AS (SELECT * FROM filtered ORDER BY added_at DESC, id LIMIT $3 OFFSET $4)
         SELECT (SELECT count(*) FROM filtered) AS total,
                COALESCE((SELECT jsonb_agg(to_jsonb(page) - 'user_id') FROM page), '[]'::jsonb) AS data",
        )
        .bind(user.id as i64)
        .bind(query_text(filter.shelf_type.as_deref()))
        .bind(limit)
        .bind(offset)
        .select_one()
        .await?
        .expect("aggregate query always returns a row");
    page_response(result, limit, offset)
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct ShelfInput {
    #[serde(alias = "shelfType")]
    #[validate(required, max_length(50))]
    shelf_type: String,
}

async fn add_shelf(
    Authenticated(user): Authenticated<User>,
    Params(book_id): Params<String>,
    Valid(input): Valid<ShelfInput>,
) -> laravel::Result<ApiResponse> {
    db::transaction(async move |tx| {
        lock_user(tx, user.id).await?;
        let inserted = tx
            .query(
                "INSERT INTO user_library (user_id, book_id, shelf_type)
             SELECT $1, id, $3 FROM books WHERE id = $2
             ON CONFLICT DO NOTHING RETURNING id",
            )
            .bind(user.id as i64)
            .bind(&book_id)
            .bind(input.shelf_type)
            .select_one()
            .await?;
        let Some(row) = inserted else {
            let book = tx
                .query("SELECT id FROM books WHERE id = $1")
                .bind(book_id)
                .select_one()
                .await?;
            return Ok(if book.is_some() {
                ApiResponse::error("INVALID_REQUEST", "Book already in this shelf")
            } else {
                ApiResponse::error("NOT_FOUND", "Book not found")
            });
        };
        one_json(
            tx.query("SELECT to_jsonb(l) - 'user_id' AS data FROM library_responses l WHERE id = $1")
                .bind(row.try_get::<String>("id")?),
            "Library item not found",
        )
        .await
    })
    .await
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct ShelvesInput {
    #[serde(default, alias = "shelfTypes")]
    #[validate(max_items(30))]
    shelf_types: Vec<String>,
}

async fn replace_shelves(
    Authenticated(user): Authenticated<User>,
    Params(book_id): Params<String>,
    Valid(input): Valid<ShelvesInput>,
) -> laravel::Result<ApiResponse> {
    if input
        .shelf_types
        .iter()
        .any(|shelf| shelf.trim().is_empty() || shelf.chars().count() > 50)
    {
        return Ok(ApiResponse::error(
            "VALIDATION_ERROR",
            "Shelf names must contain 1 to 50 characters",
        ));
    }
    db::transaction(async move |tx| {
        lock_user(tx, user.id).await?;
        let book = tx
            .query("SELECT id FROM books WHERE id = $1 FOR KEY SHARE")
            .bind(&book_id)
            .select_one()
            .await?;
        if book.is_none() {
            return Ok(ApiResponse::error("NOT_FOUND", "Book not found"));
        }
        tx.query(
            "DELETE FROM user_library WHERE user_id = $1 AND book_id = $2
             AND shelf_type NOT IN (SELECT jsonb_array_elements_text($3))",
        )
        .bind(user.id as i64)
        .bind(&book_id)
        .bind(json!(input.shelf_types))
        .statement()
        .await?;
        tx.query(
            "INSERT INTO user_library (user_id, book_id, shelf_type)
             SELECT $1, $2, shelf FROM jsonb_array_elements_text($3) AS shelf ON CONFLICT DO NOTHING",
        )
        .bind(user.id as i64)
        .bind(&book_id)
        .bind(json!(input.shelf_types))
        .statement()
        .await?;
        list_json(
            tx.query(
                "SELECT to_jsonb(l) - 'user_id' AS data FROM library_responses l
             WHERE user_id = $1 AND book_id = $2 ORDER BY added_at DESC, id",
            )
            .bind(user.id as i64)
            .bind(book_id),
        )
        .await
    })
    .await
}

async fn remove_shelf(
    Authenticated(user): Authenticated<User>,
    Params(book_id): Params<String>,
    Query(filter): Query<LibraryFilter>,
) -> laravel::Result<ApiResponse> {
    db::transaction(async move |tx| {
        lock_user(tx, user.id).await?;
        tx.query(
            "DELETE FROM user_library WHERE user_id = $1 AND book_id = $2 AND ($3::text IS NULL OR shelf_type = $3)",
        )
        .bind(user.id as i64)
        .bind(book_id)
        .bind(query_text(filter.shelf_type.as_deref()))
        .statement()
        .await?;
        Ok(ApiResponse::success(Value::Null))
    })
    .await
}

pub(super) async fn lock_user(tx: &mut db::Transaction<'_>, user_id: u64) -> laravel::Result<()> {
    tx.query("SELECT id FROM users WHERE id = $1 FOR UPDATE")
        .bind(user_id as i64)
        .select_one()
        .await?;
    Ok(())
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct Device {
    #[validate(required, max_length(20))]
    platform: String,
    #[validate(required, max_length(512))]
    token: String,
    #[serde(alias = "appVersion")]
    #[validate(max_length(50))]
    app_version: Option<String>,
}

async fn register_device(
    Authenticated(user): Authenticated<User>,
    Valid(input): Valid<Device>,
) -> laravel::Result<ApiResponse> {
    one_json(
        db::default_connection()?
            .query(
                "INSERT INTO devices (user_id, platform, token, app_version) VALUES ($1, $2, $3, $4)
         ON CONFLICT (token) DO UPDATE SET user_id = EXCLUDED.user_id, platform = EXCLUDED.platform,
          app_version = COALESCE(EXCLUDED.app_version, devices.app_version), updated_at = now()
         RETURNING jsonb_build_object('id', id) AS data",
            )
            .bind(user.id as i64)
            .bind(input.platform)
            .bind(input.token)
            .bind(input.app_version),
        "Device not found",
    )
    .await
}

async fn unregister_device(
    Authenticated(user): Authenticated<User>,
    Params(id): Params<String>,
) -> laravel::Result<ApiResponse> {
    let deleted = db::default_connection()?
        .query("DELETE FROM devices WHERE user_id = $1 AND id = $2")
        .bind(user.id as i64)
        .bind(id)
        .statement()
        .await?;
    Ok(if deleted.rows_affected() == 0 {
        ApiResponse::error("NOT_FOUND", "Device not found")
    } else {
        ApiResponse::success(Value::Null)
    })
}
