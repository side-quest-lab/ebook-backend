use laravel::db;
use laravel::prelude::*;
use laravel::time::civil::Date;
use laravel::validation::Validate;
use serde::Deserialize;
use serde_json::Value;

use super::{User, lock_user};
use crate::routes::api::catalog::{Page, list_json, one_json, page_response};
use crate::routes::api::envelope::ApiResponse;

pub(super) fn routes(route: &mut Router) {
    route.get("/continue-reading", continuing);
    route.post("/reading-progress", progress);
    route.get("/stats", stats);
    route.post("/stats", update_stats);
    route.get("/achievements", achievements);
    route.get("/goals", goals);
    route.post("/goals", create_goal);
    route.patch("/goals/{id}", edit_goal);
    route.delete("/goals/{id}", delete_goal);
}

async fn continuing(
    Authenticated(user): Authenticated<User>,
    Query(page): Query<Page>,
) -> laravel::Result<ApiResponse> {
    let (limit, offset) = page.bounds();
    let row = db::default_connection()?
        .query(
            "WITH filtered AS (
            SELECT p.id AS progress_id, p.book_id, b.title, b.author, b.cover_url,
                   p.progress_percent, p.current_page, p.current_chapter, p.last_read_at
            FROM reading_progress p JOIN books b ON b.id = p.book_id
            WHERE p.user_id = $1 AND p.status NOT IN ('finished', 'abandoned')
         ), page AS (SELECT * FROM filtered ORDER BY last_read_at DESC, progress_id LIMIT $2 OFFSET $3)
         SELECT (SELECT count(*) FROM filtered) AS total,
                COALESCE((SELECT jsonb_agg(page) FROM page), '[]'::jsonb) AS data",
        )
        .bind(user.id as i64)
        .bind(limit)
        .bind(offset)
        .select_one()
        .await?
        .expect("aggregate query always returns a row");
    page_response(row, limit, offset)
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct Progress {
    #[serde(alias = "bookId")]
    #[validate(required, max_length(255))]
    book_id: String,
    #[serde(alias = "progressPercent")]
    #[validate(between(0, 100))]
    progress_percent: Option<f64>,
    #[serde(alias = "currentPage")]
    #[validate(min_value(0))]
    current_page: Option<i32>,
    #[serde(alias = "currentChapter")]
    #[validate(min_value(0))]
    current_chapter: Option<i32>,
    #[serde(alias = "durationSeconds")]
    #[validate(between(0, 86400))]
    duration_seconds: Option<i32>,
    status: Option<String>,
}

async fn progress(
    Authenticated(user): Authenticated<User>,
    Valid(input): Valid<Progress>,
) -> laravel::Result<ApiResponse> {
    if input
        .status
        .as_deref()
        .is_some_and(|status| !matches!(status, "reading" | "finished" | "abandoned"))
    {
        return Ok(ApiResponse::error("VALIDATION_ERROR", "Invalid reading status"));
    }
    db::transaction(async move |tx| {
        let updated = tx.query(
            "INSERT INTO reading_progress (user_id, book_id, progress_percent, current_page, current_chapter, status)
             SELECT $1, id, COALESCE($3::double precision, 0), COALESCE($4, 0), $5, COALESCE($6, 'reading')
             FROM books WHERE id = $2
             ON CONFLICT (user_id, book_id) DO UPDATE SET
                progress_percent = COALESCE($3, reading_progress.progress_percent),
                current_page = COALESCE($4, reading_progress.current_page),
                current_chapter = COALESCE($5, reading_progress.current_chapter),
                status = COALESCE($6, reading_progress.status), last_read_at = now()",
        ).bind(user.id as i64).bind(input.book_id).bind(input.progress_percent).bind(input.current_page)
            .bind(input.current_chapter).bind(input.status).statement().await?;
        if updated.rows_affected() == 0 {
            return Ok(ApiResponse::error("NOT_FOUND", "Book not found"));
        }
        let duration = input.duration_seconds.unwrap_or_default();
        if duration > 0 {
            tx.query(
                "INSERT INTO reading_stats (user_id, date, reading_time_minutes) VALUES ($1, CURRENT_DATE, $2)
                 ON CONFLICT (user_id, date) DO UPDATE
                 SET reading_time_minutes = reading_stats.reading_time_minutes + EXCLUDED.reading_time_minutes",
            )
            .bind(user.id as i64)
            .bind((duration + 59) / 60)
            .statement()
            .await?;
        }
        Ok(ApiResponse::success(Value::Null))
    })
    .await
}

#[laravel::query]
struct StatsPeriod {
    period: Option<String>,
}

async fn stats(
    Authenticated(user): Authenticated<User>,
    Query(input): Query<StatsPeriod>,
) -> laravel::Result<ApiResponse> {
    list_json(
        db::default_connection()?
            .query(
                "SELECT to_jsonb(s) - 'user_id' AS data FROM reading_stats s WHERE user_id = $1
          AND date BETWEEN (CURRENT_DATE - CASE $2 WHEN 'month' THEN interval '1 month'
            WHEN 'year' THEN interval '1 year' ELSE interval '1 week' END)::date AND CURRENT_DATE
         ORDER BY date",
            )
            .bind(user.id as i64)
            .bind(input.period),
    )
    .await
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct StatsInput {
    #[validate(required)]
    date: Date,
    #[serde(alias = "pagesRead")]
    #[validate(min_value(0))]
    pages_read: Option<i32>,
    #[serde(alias = "readingTimeMinutes")]
    #[validate(min_value(0))]
    reading_time_minutes: Option<i32>,
    #[serde(alias = "booksCompleted")]
    #[validate(min_value(0))]
    books_completed: Option<i32>,
}

async fn update_stats(
    Authenticated(user): Authenticated<User>,
    Valid(input): Valid<StatsInput>,
) -> laravel::Result<ApiResponse> {
    one_json(
        db::default_connection()?
            .query(
                "INSERT INTO reading_stats AS s (user_id, date, pages_read, reading_time_minutes, books_completed)
         VALUES ($1, $2, COALESCE($3, 0), COALESCE($4, 0), COALESCE($5, 0))
         ON CONFLICT (user_id, date) DO UPDATE SET pages_read = COALESCE($3, s.pages_read),
          reading_time_minutes = COALESCE($4, s.reading_time_minutes), books_completed = COALESCE($5, s.books_completed)
         RETURNING to_jsonb(s) - 'user_id' AS data",
            )
            .bind(user.id as i64)
            .bind(input.date)
            .bind(input.pages_read)
            .bind(input.reading_time_minutes)
            .bind(input.books_completed),
        "Reading stat not found",
    )
    .await
}

async fn achievements(Authenticated(user): Authenticated<User>) -> laravel::Result<ApiResponse> {
    list_json(db::default_connection()?.query(
        "SELECT to_jsonb(a) || jsonb_build_object('unlocked', ua.unlocked_at IS NOT NULL, 'unlocked_at', ua.unlocked_at)
            AS data FROM achievements a LEFT JOIN user_achievements ua
              ON ua.achievement_id = a.id AND ua.user_id = $1 ORDER BY a.category, a.threshold, a.id",
    ).bind(user.id as i64)).await
}

async fn goals(Authenticated(user): Authenticated<User>) -> laravel::Result<ApiResponse> {
    list_json(
        db::default_connection()?
            .query(
                "SELECT to_jsonb(g) - 'user_id' AS data FROM reading_goal_responses g
         WHERE user_id = $1 AND is_active ORDER BY period_end, id",
            )
            .bind(user.id as i64),
    )
    .await
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct CreateGoal {
    #[serde(rename = "type")]
    #[validate(required)]
    kind: String,
    #[serde(alias = "targetValue")]
    #[validate(required, min_value(1))]
    target_value: i32,
    #[serde(alias = "periodStart")]
    #[validate(required)]
    period_start: Date,
    #[serde(alias = "periodEnd")]
    #[validate(required)]
    period_end: Date,
}

#[derive(Deserialize, Validate)]
#[validate(anyone)]
struct EditGoal {
    #[serde(rename = "type")]
    kind: Option<String>,
    #[serde(alias = "targetValue")]
    #[validate(min_value(1))]
    target_value: Option<i32>,
    #[serde(alias = "periodStart")]
    period_start: Option<Date>,
    #[serde(alias = "periodEnd")]
    period_end: Option<Date>,
    #[serde(alias = "isActive")]
    is_active: Option<bool>,
}

fn valid_goal_type(kind: &str) -> bool {
    matches!(kind, "pages" | "minutes" | "time" | "books")
}

async fn create_goal(
    Authenticated(user): Authenticated<User>,
    Valid(input): Valid<CreateGoal>,
) -> laravel::Result<ApiResponse> {
    if !valid_goal_type(&input.kind) || input.period_end < input.period_start {
        return Ok(ApiResponse::error(
            "VALIDATION_ERROR",
            "Invalid goal type or date range",
        ));
    }
    db::transaction(async move |tx| {
        lock_user(tx, user.id).await?;
        let row = tx
            .query(
                "INSERT INTO reading_goals (user_id, type, target_value, period_start, period_end)
             VALUES ($1, $2, $3, $4, $5)
             ON CONFLICT (user_id, type, period_start, period_end)
             DO UPDATE SET target_value = EXCLUDED.target_value, is_active = true RETURNING id",
            )
            .bind(user.id as i64)
            .bind(input.kind)
            .bind(input.target_value)
            .bind(input.period_start)
            .bind(input.period_end)
            .select_one()
            .await?
            .expect("upsert returns one goal");
        goal(tx, user.id, row.try_get("id")?).await
    })
    .await
}

async fn edit_goal(
    Authenticated(user): Authenticated<User>,
    Params(id): Params<String>,
    Valid(input): Valid<EditGoal>,
) -> laravel::Result<ApiResponse> {
    if input.kind.as_deref().is_some_and(|kind| !valid_goal_type(kind)) {
        return Ok(ApiResponse::error("VALIDATION_ERROR", "Invalid goal type"));
    }
    db::transaction(async move |tx| {
        lock_user(tx, user.id).await?;
        let current = tx
            .query("SELECT type, period_start, period_end FROM reading_goals WHERE id = $1 AND user_id = $2")
            .bind(&id)
            .bind(user.id as i64)
            .select_one()
            .await?;
        let Some(current) = current else {
            return Ok(ApiResponse::error("NOT_FOUND", "Reading goal not found"));
        };
        let kind = input.kind.unwrap_or(current.try_get("type")?);
        let period_start = input.period_start.unwrap_or(current.try_get("period_start")?);
        let period_end = input.period_end.unwrap_or(current.try_get("period_end")?);
        if period_end < period_start {
            return Ok(ApiResponse::error("VALIDATION_ERROR", "Invalid goal date range"));
        }
        let updated = tx
            .query(
                "UPDATE reading_goals g SET type = $3, target_value = COALESCE($4, target_value),
                period_start = $5, period_end = $6, is_active = COALESCE($7, is_active)
             WHERE id = $1 AND user_id = $2 AND NOT EXISTS (
                SELECT 1 FROM reading_goals duplicate WHERE duplicate.user_id = $2 AND duplicate.type = $3
                 AND duplicate.period_start = $5 AND duplicate.period_end = $6 AND duplicate.id <> g.id)",
            )
            .bind(&id)
            .bind(user.id as i64)
            .bind(kind)
            .bind(input.target_value)
            .bind(period_start)
            .bind(period_end)
            .bind(input.is_active)
            .statement()
            .await?;
        if updated.rows_affected() == 0 {
            return Ok(ApiResponse::error(
                "INVALID_REQUEST",
                "A goal already exists for this period",
            ));
        }
        goal(tx, user.id, id).await
    })
    .await
}

async fn goal(tx: &mut db::Transaction<'_>, user_id: u64, id: String) -> laravel::Result<ApiResponse> {
    one_json(
        tx.query("SELECT to_jsonb(g) - 'user_id' AS data FROM reading_goal_responses g WHERE user_id = $1 AND id = $2")
            .bind(user_id as i64)
            .bind(id),
        "Reading goal not found",
    )
    .await
}

async fn delete_goal(
    Authenticated(user): Authenticated<User>,
    Params(id): Params<String>,
) -> laravel::Result<ApiResponse> {
    let updated = db::default_connection()?
        .query("UPDATE reading_goals SET is_active = false WHERE id = $1 AND user_id = $2")
        .bind(id)
        .bind(user.id as i64)
        .statement()
        .await?;
    Ok(if updated.rows_affected() == 0 {
        ApiResponse::error("NOT_FOUND", "Reading goal not found")
    } else {
        ApiResponse::success(Value::Null)
    })
}
