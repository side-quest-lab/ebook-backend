use laravel::auth::Authenticate;
use laravel::db;
use laravel::prelude::*;
use laravel::validation::Validate;
use serde::Deserialize;

use super::auth::BearerSessions;
use super::catalog::{list_json, one_json, page_response, query_text};
use super::envelope::ApiResponse;
use super::notifications;
use super::users::lock_user;
use crate::models::User;

pub(super) fn routes(route: &mut Router) {
    route
        .prefix("/borrows")
        .middleware(Authenticate::via::<BearerSessions>())
        .group(|route| {
            route.get("/", history);
            route.post("/", checkout);
            route.get("/limits", limits);
            route.get("/active", active);
            route.get("/{id}", detail);
            route.post("/{id}/return", return_book);
            route.post("/{id}/renew", renew);
        });
}

const LIMITS: &str = "SELECT l.*, count(b.id) AS current_total_borrows,
        count(b.id) FILTER (WHERE b.format_type = 'physical') AS current_physical_borrows,
        count(b.id) FILTER (WHERE b.format_type <> 'physical') AS current_digital_borrows
     FROM users u JOIN membership_limits l ON l.tier = u.tier
     LEFT JOIN borrows b ON b.user_id = u.id AND b.status = 'active'
     WHERE u.id = $1 GROUP BY l.tier";

const DETAIL: &str = "SELECT to_jsonb(b) - 'user_id' AS data FROM borrow_responses b WHERE user_id = $1 AND id = $2";

async fn limits(Authenticated(user): Authenticated<User>) -> laravel::Result<ApiResponse> {
    one_json(
        db::default_connection()?
            .query(
                "SELECT to_jsonb(l) AS data FROM (
            SELECT m.*, count(b.id) AS current_total_borrows,
                count(b.id) FILTER (WHERE b.format_type = 'physical') AS current_physical_borrows,
                count(b.id) FILTER (WHERE b.format_type <> 'physical') AS current_digital_borrows
            FROM users u JOIN membership_limits m ON m.tier = u.tier
            LEFT JOIN borrows b ON b.user_id = u.id AND b.status = 'active'
            WHERE u.id = $1 GROUP BY m.tier
         ) l",
            )
            .bind(user.id as i64),
        "Membership limits not found",
    )
    .await
}

async fn active(Authenticated(user): Authenticated<User>) -> laravel::Result<ApiResponse> {
    list_json(db::default_connection()?.query(
        "SELECT to_jsonb(b) - 'user_id' AS data FROM borrow_responses b WHERE user_id = $1 AND status = 'active'
         ORDER BY borrowed_at DESC, id",
    ).bind(user.id as i64)).await
}

#[laravel::query]
struct History {
    status: Option<String>,
    limit: Option<i64>,
    offset: Option<i64>,
}

async fn history(
    Authenticated(user): Authenticated<User>,
    Query(input): Query<History>,
) -> laravel::Result<ApiResponse> {
    let limit = input.limit.unwrap_or(20).clamp(1, 100);
    let offset = input.offset.unwrap_or_default().max(0);
    let row = db::default_connection()?.query(
        "WITH filtered AS (SELECT * FROM borrow_responses WHERE user_id = $1 AND ($2::text IS NULL OR $2 = status)),
              page AS (SELECT * FROM filtered ORDER BY borrowed_at DESC, id LIMIT $3 OFFSET $4)
         SELECT (SELECT count(*) FROM filtered) AS total,
                COALESCE((SELECT jsonb_agg(to_jsonb(page) - 'user_id') FROM page), '[]'::jsonb) AS data",
    ).bind(user.id as i64).bind(query_text(input.status.as_deref())).bind(limit).bind(offset).select_one().await?
        .expect("aggregate query always returns a row");
    page_response(row, limit, offset)
}

async fn detail(Authenticated(user): Authenticated<User>, Params(id): Params<String>) -> laravel::Result<ApiResponse> {
    one_json(
        db::default_connection()?.query(DETAIL).bind(user.id as i64).bind(id),
        "Borrow record not found",
    )
    .await
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct BorrowInput {
    #[serde(alias = "bookId")]
    #[validate(required, max_length(255))]
    book_id: String,
    #[serde(alias = "formatType")]
    #[validate(required, max_length(50))]
    format_type: String,
}

async fn checkout(
    Authenticated(user): Authenticated<User>,
    Valid(input): Valid<BorrowInput>,
) -> laravel::Result<ApiResponse> {
    if user.email_verified_at.is_none() {
        return Ok(ApiResponse::error(
            "EMAIL_NOT_VERIFIED",
            "Email must be verified before borrowing",
        ));
    }
    let format = input.format_type.to_ascii_lowercase();
    let physical = format == "physical";
    db::transaction(async move |tx| {
        lock_user(tx, user.id).await?;
        let limits = tx.query(LIMITS).bind(user.id as i64).select_one().await?
            .expect("an authenticated user has a membership tier");
        let (format_count, format_cap) = if physical {
            ("current_physical_borrows", "max_physical_books")
        } else {
            ("current_digital_borrows", "max_digital_books")
        };
        if limits.try_get::<i64>("current_total_borrows")? >= i64::from(limits.try_get::<i32>("max_total_borrows")?)
            || limits.try_get::<i64>(format_count)? >= i64::from(limits.try_get::<i32>(format_cap)?) {
            return Ok(ApiResponse::error("INVALID_REQUEST", "Borrow limit reached"));
        }
        let book = tx.query("SELECT $2 = ANY(formats) AS supports_format, available_copies FROM books WHERE id = $1 FOR UPDATE")
            .bind(&input.book_id).bind(&format).select_one().await?;
        let Some(book) = book else {
            return Ok(ApiResponse::error("NOT_FOUND", "Book not found"));
        };
        if !physical && !book.try_get::<bool>("supports_format")? {
            return Ok(ApiResponse::error("VALIDATION_ERROR", "No copies available in that format"));
        }
        let mut copy_id: Option<String> = None;
        if physical {
            if book.try_get::<i32>("available_copies")? == 0 {
                return Ok(ApiResponse::error("INVALID_REQUEST", "No available copies"));
            }
            let copy = tx.query(
                "UPDATE book_copies SET status = 'borrowed' WHERE id = (
                    SELECT id FROM book_copies WHERE book_id = $1 AND format = 'physical' AND status = 'available'
                    ORDER BY id LIMIT 1 FOR UPDATE
                 ) RETURNING id",
            ).bind(&input.book_id).select_one().await?;
            let Some(copy) = copy else { return Ok(ApiResponse::error("INVALID_REQUEST", "No available copies")); };
            copy_id = Some(copy.try_get("id")?);
            tx.query("UPDATE books SET available_copies = available_copies - 1 WHERE id = $1")
                .bind(&input.book_id).statement().await?;
        }
        let borrow = tx.query(
            "INSERT INTO borrows (user_id, book_id, copy_id, format_type, due_date, max_renewals, late_fee_per_day)
             SELECT $1, $2, $3, $4, now() + make_interval(days => l.borrow_duration_days), l.max_renewals, l.daily_late_fee
             FROM users u JOIN membership_limits l ON l.tier = u.tier WHERE u.id = $1 RETURNING id",
        ).bind(user.id as i64).bind(input.book_id).bind(copy_id).bind(format).select_one().await?
            .expect("a borrow is inserted for the authenticated user");
        let id: String = borrow.try_get("id")?;
        notifications::borrow_approved(tx, user.id, &id).await?;
        one_json(tx.query(DETAIL).bind(user.id as i64).bind(id), "Borrow record not found").await
    }).await
}

async fn return_book(
    Authenticated(user): Authenticated<User>,
    Params(id): Params<String>,
) -> laravel::Result<ApiResponse> {
    db::transaction(async move |tx| {
        lock_user(tx, user.id).await?;
        let updated = tx
            .query(
                "UPDATE borrows SET status = 'returned', returned_at = now()
             WHERE id = $1 AND user_id = $2 AND status = 'active' RETURNING book_id, copy_id",
            )
            .bind(&id)
            .bind(user.id as i64)
            .select_one()
            .await?;
        let Some(row) = updated else {
            return unavailable(tx, user.id, &id, "Borrow is not active").await;
        };
        if let Some(copy_id) = row.try_get::<Option<String>>("copy_id")? {
            tx.query("UPDATE books SET available_copies = available_copies + 1 WHERE id = $1")
                .bind(row.try_get::<String>("book_id")?)
                .statement()
                .await?;
            tx.query("UPDATE book_copies SET status = 'available' WHERE id = $1")
                .bind(copy_id)
                .statement()
                .await?;
        }
        one_json(
            tx.query(DETAIL).bind(user.id as i64).bind(id),
            "Borrow record not found",
        )
        .await
    })
    .await
}

async fn renew(Authenticated(user): Authenticated<User>, Params(id): Params<String>) -> laravel::Result<ApiResponse> {
    db::transaction(async move |tx| {
        lock_user(tx, user.id).await?;
        let updated = tx
            .query(
                "UPDATE borrows b SET renewal_count = b.renewal_count + 1,
                 due_date = b.due_date + make_interval(days => l.borrow_duration_days)
             FROM users u JOIN membership_limits l ON l.tier = u.tier
             WHERE b.id = $1 AND b.user_id = $2 AND u.id = b.user_id
             AND b.status = 'active' AND b.renewal_count < b.max_renewals",
            )
            .bind(&id)
            .bind(user.id as i64)
            .statement()
            .await?;
        if updated.rows_affected() == 0 {
            return unavailable(tx, user.id, &id, "Borrow is inactive or maximum renewals reached").await;
        }
        one_json(
            tx.query(DETAIL).bind(user.id as i64).bind(id),
            "Borrow record not found",
        )
        .await
    })
    .await
}

async fn unavailable(
    tx: &mut db::Transaction<'_>,
    user_id: u64,
    id: &str,
    message: &str,
) -> laravel::Result<ApiResponse> {
    let exists = tx
        .query("SELECT id FROM borrows WHERE id = $1 AND user_id = $2")
        .bind(id)
        .bind(user_id as i64)
        .select_one()
        .await?
        .is_some();
    Ok(if exists {
        ApiResponse::error("INVALID_REQUEST", message)
    } else {
        ApiResponse::error("NOT_FOUND", "Borrow record not found")
    })
}
