use laravel::auth::Authenticate;
use laravel::db;
use laravel::prelude::*;
use laravel::validation::Validate;
use serde::Deserialize;
use serde_json::{Value, json};

use super::auth::BearerSessions;
use super::catalog::{list_json, one_json};
use super::envelope::ApiResponse;
use super::users::lock_user;
use crate::models::User;

pub(super) fn routes(route: &mut Router) {
    route
        .prefix("/notifications")
        .middleware(Authenticate::via::<BearerSessions>())
        .group(|route| {
            route.get("/", inbox);
            route.get("/unread-count", unread_count);
            route.patch("/{id}/read", mark_read);
            route.post("/read-all", mark_all);
            route.delete("/{id}", delete);
            route.get("/preferences", preferences);
            route.patch("/preferences", update_preference);
        });
}

#[laravel::query]
struct Inbox {
    unread: Option<bool>,
    limit: Option<i64>,
    offset: Option<i64>,
}

async fn inbox(Authenticated(user): Authenticated<User>, Query(filter): Query<Inbox>) -> laravel::Result<ApiResponse> {
    let limit = filter.limit.unwrap_or(20).clamp(1, 100);
    let offset = filter.offset.unwrap_or_default().max(0);
    let row = db::default_connection()?
        .query(
            "WITH filtered AS (SELECT * FROM notifications WHERE user_id = $1 AND (NOT $2 OR NOT is_read)),
              page AS (SELECT * FROM filtered ORDER BY created_at DESC, id LIMIT $3 OFFSET $4)
         SELECT (SELECT count(*) FROM filtered) AS total,
                (SELECT count(*) FROM notifications WHERE user_id = $1 AND NOT is_read) AS unread_count,
                COALESCE((SELECT jsonb_agg(to_jsonb(page) - 'user_id') FROM page), '[]'::jsonb) AS data",
        )
        .bind(user.id as i64)
        .bind(filter.unread.unwrap_or_default())
        .bind(limit)
        .bind(offset)
        .select_one()
        .await?
        .expect("aggregate query always returns a row");
    Ok(ApiResponse::with_meta(
        row.try_get("data")?,
        json!({
            "total": row.try_get::<i64>("total")?, "limit": limit, "offset": offset,
            "unread_count": row.try_get::<i64>("unread_count")?
        }),
    ))
}

async fn unread_count(Authenticated(user): Authenticated<User>) -> laravel::Result<ApiResponse> {
    one_json(db::default_connection()?.query(
        "SELECT jsonb_build_object('count', count(*)) AS data FROM notifications WHERE user_id = $1 AND NOT is_read",
    ).bind(user.id as i64), "Unread count not found").await
}

async fn mark_read(
    Authenticated(user): Authenticated<User>,
    Params(id): Params<String>,
) -> laravel::Result<ApiResponse> {
    one_json(
        db::default_connection()?
            .query(
                "UPDATE notifications n SET is_read = true WHERE user_id = $1 AND id = $2
         RETURNING to_jsonb(n) - 'user_id' AS data",
            )
            .bind(user.id as i64)
            .bind(id),
        "Notification not found",
    )
    .await
}

async fn mark_all(Authenticated(user): Authenticated<User>) -> laravel::Result<ApiResponse> {
    db::default_connection()?
        .query("UPDATE notifications SET is_read = true WHERE user_id = $1 AND NOT is_read")
        .bind(user.id as i64)
        .statement()
        .await?;
    Ok(ApiResponse::success(Value::Null))
}

async fn delete(Authenticated(user): Authenticated<User>, Params(id): Params<String>) -> laravel::Result<ApiResponse> {
    let deleted = db::default_connection()?
        .query("DELETE FROM notifications WHERE user_id = $1 AND id = $2")
        .bind(user.id as i64)
        .bind(id)
        .statement()
        .await?;
    Ok(if deleted.rows_affected() == 0 {
        ApiResponse::error("NOT_FOUND", "Notification not found")
    } else {
        ApiResponse::success(Value::Null)
    })
}

async fn preferences(Authenticated(user): Authenticated<User>) -> laravel::Result<ApiResponse> {
    list_json(db::default_connection()?.query(
        "SELECT to_jsonb(p) - 'user_id' AS data FROM notification_preferences p WHERE user_id = $1 ORDER BY type",
    ).bind(user.id as i64)).await
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct Preference {
    #[serde(rename = "type")]
    #[validate(required, max_length(50))]
    kind: String,
    enabled: bool,
}

async fn update_preference(
    Authenticated(user): Authenticated<User>,
    Valid(input): Valid<Preference>,
) -> laravel::Result<ApiResponse> {
    db::transaction(async move |tx| {
        lock_user(tx, user.id).await?;
        one_json(
            tx.query(
                "INSERT INTO notification_preferences AS p (user_id, type, enabled) VALUES ($1, $2, $3)
             ON CONFLICT (user_id, type) DO UPDATE SET enabled = EXCLUDED.enabled
             RETURNING to_jsonb(p) - 'user_id' AS data",
            )
            .bind(user.id as i64)
            .bind(input.kind)
            .bind(input.enabled),
            "Preference not found",
        )
        .await
    })
    .await
}

pub(super) async fn borrow_approved(tx: &mut db::Transaction<'_>, user_id: u64, id: &str) -> laravel::Result<()> {
    tx.query(
        "INSERT INTO notifications (user_id, type, title, body, action_id, action_type)
         SELECT b.user_id, 'borrow_approved', 'Book borrowed', 'You borrowed: ' || b.book_title, b.id, 'borrow'
         FROM borrow_responses b WHERE b.user_id = $1 AND b.id = $2
         AND NOT EXISTS (SELECT 1 FROM notification_preferences
                          WHERE user_id = $1 AND type = 'borrow_approved' AND NOT enabled)",
    )
    .bind(user_id as i64)
    .bind(id)
    .statement()
    .await?;
    Ok(())
}
