use laravel::auth::Authenticate;
use laravel::db;
use laravel::prelude::*;
use laravel::storage;
use serde_json::{Value, json};

use super::auth::BearerSessions;
use super::envelope::ApiResponse;
use crate::models::User;

const URL_SECONDS: i64 = 900;

pub(super) fn routes(route: &mut Router) {
    route.middleware(Authenticate::via::<BearerSessions>()).group(|route| {
        route.get("/books/{id}/pdf", pdf);
        route.get("/books/{id}/chapters", chapters);
        route.get("/books/{id}/audio/{chapter_id}", audio);
        route.post(
            "/admin/books/{id}/cover",
            async |Authenticated(user): Authenticated<User>,
                   Params(id): Params<String>,
                   Query(input): Query<Upload>| { upload(user, id, "cover", input).await },
        );
        route.post(
            "/admin/books/{id}/pdf",
            async |Authenticated(user): Authenticated<User>,
                   Params(id): Params<String>,
                   Query(input): Query<Upload>| { upload(user, id, "pdf", input).await },
        );
        route.post(
            "/admin/books/{id}/audio",
            async |Authenticated(user): Authenticated<User>,
                   Params(id): Params<String>,
                   Query(input): Query<Upload>| { upload(user, id, "audio", input).await },
        );
    });
}

#[laravel::query]
struct Upload {
    #[serde(alias = "contentType")]
    content_type: Option<String>,
    #[serde(alias = "chapterId")]
    chapter_id: Option<i32>,
}

async fn upload(user: User, id: String, kind: &str, input: Upload) -> laravel::Result<ApiResponse> {
    if user.role != "ADMIN" {
        return Ok(ApiResponse::error("FORBIDDEN", "Administrator access is required"));
    }
    let book = db::default_connection()?
        .query("SELECT id, pdf_key, audio_key, duration_minutes FROM books WHERE id = $1")
        .bind(&id)
        .select_one()
        .await?;
    let Some(book) = book else {
        return Ok(ApiResponse::error("NOT_FOUND", "Book not found"));
    };
    let (key, content_type) = match kind {
        "cover" => (format!("covers/{id}/cover.jpg"), "image/jpeg"),
        "pdf" => (
            book.try_get::<Option<String>>("pdf_key")?
                .unwrap_or_else(|| format!("pdfs/{id}/book.pdf")),
            "application/pdf",
        ),
        _ => {
            let chapter = input.chapter_id.unwrap_or(1);
            if !(1..=chapter_count(book.try_get("duration_minutes")?)).contains(&chapter) {
                return Ok(ApiResponse::error("VALIDATION_ERROR", "Invalid chapter ID"));
            }
            let prefix = book
                .try_get::<Option<String>>("audio_key")?
                .unwrap_or_else(|| format!("audio/{id}"));
            (chapter_key(&prefix, chapter), "audio/mpeg")
        }
    };
    if input.content_type.as_deref().is_some_and(|value| value != content_type) {
        return Ok(ApiResponse::error("VALIDATION_ERROR", "Invalid content type"));
    }
    let signed = storage::disk("s3")?
        .temporary_upload_url(&key, URL_SECONDS.seconds())
        .await?;
    let mut headers = serde_json::Map::new();
    for (name, value) in &signed.headers {
        headers.insert(
            name.to_string(),
            Value::from(value.to_str().map_err(std::io::Error::other)?),
        );
    }
    headers
        .entry("content-type")
        .or_insert_with(|| Value::from(content_type));
    Ok(ApiResponse::success(json!({
        "url": signed.url, "method": signed.method.as_str(), "headers": headers, "key": key,
        "expires_in_seconds": URL_SECONDS
    })))
}

async fn pdf(Params(id): Params<String>) -> laravel::Result<ApiResponse> {
    let book = db::default_connection()?
        .query(
            "SELECT COALESCE(pdf_key, CASE WHEN 'pdf' = ANY(formats) THEN 'pdfs/' || id || '/book.pdf' END) AS key
         FROM books WHERE id = $1",
        )
        .bind(id)
        .select_one()
        .await?;
    let key = book
        .as_ref()
        .map(|book| book.try_get::<Option<String>>("key"))
        .transpose()?
        .flatten();
    match key {
        Some(key) => download(&key).await,
        None => Ok(ApiResponse::error("NOT_FOUND", "PDF not available for this book")),
    }
}

async fn audio_book(id: &str) -> laravel::Result<Option<(String, i32)>> {
    let row = db::default_connection()?
        .query(
            "SELECT COALESCE(audio_key, CASE WHEN 'audio' = ANY(formats) THEN 'audio/' || id END) AS key,
                duration_minutes FROM books WHERE id = $1",
        )
        .bind(id)
        .select_one()
        .await?;
    let Some(row) = row else {
        return Ok(None);
    };
    let count = chapter_count(row.try_get("duration_minutes")?);
    Ok(row.try_get::<Option<String>>("key")?.map(|key| (key, count)))
}

fn chapter_count(duration_minutes: Option<i32>) -> i32 {
    (duration_minutes.unwrap_or_default() / 15).clamp(1, 1_000)
}

fn chapter_key(prefix: &str, chapter: i32) -> String {
    format!("{}/{chapter}.mp3", prefix.trim_end_matches('/'))
}

async fn chapters(Params(id): Params<String>) -> laravel::Result<ApiResponse> {
    let Some((prefix, count)) = audio_book(&id).await? else {
        return Ok(ApiResponse::error("NOT_FOUND", "Audiobook not available for this book"));
    };
    let chapters = (1..=count)
        .map(|chapter| {
            json!({
                "id": chapter.to_string(), "title": format!("Chapter {chapter}"),
                "duration_seconds": 900, "audio_key": chapter_key(&prefix, chapter)
            })
        })
        .collect::<Vec<_>>();
    Ok(ApiResponse::success(Value::Array(chapters)))
}

async fn audio(Params((id, chapter)): Params<(String, i32)>) -> laravel::Result<ApiResponse> {
    let Some((prefix, count)) = audio_book(&id).await? else {
        return Ok(ApiResponse::error("NOT_FOUND", "Audiobook not available for this book"));
    };
    if !(1..=count).contains(&chapter) {
        return Ok(ApiResponse::error("NOT_FOUND", "Chapter not found"));
    }
    download(&chapter_key(&prefix, chapter)).await
}

async fn download(key: &str) -> laravel::Result<ApiResponse> {
    let url = storage::disk("s3")?.temporary_url(key, URL_SECONDS.seconds()).await?;
    Ok(ApiResponse::success(
        json!({ "url": url, "expires_in_seconds": URL_SECONDS }),
    ))
}
