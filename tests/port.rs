use laravel::db;
use laravel::testing::prelude::*;
use serde_json::Value;
use sha2::{Digest, Sha256};

async fn register(app: &Application, email: &str) -> String {
    let data = success(
        app.post("/api/auth/register")
            .json(json!({
                "first_name": "First", "last_name": "Last", "email": email, "password": "the old password"
            }))
            .await
            .json(),
    );
    bearer(data["tokens"]["access_token"].as_str().unwrap())
}

fn bearer(token: &str) -> String {
    format!("Bearer {token}")
}

fn success(body: Value) -> Value {
    assert_eq!(body["status"]["code"], "SUCCESS", "{body}");
    body["data"].clone()
}

async fn catalog_fixtures(app: &Application) {
    app.scope(async || {
        let db = db::default_connection().unwrap();
        for sql in [
            "INSERT INTO books (id, title, author, isbn, formats, available_copies, total_copies, duration_minutes)
             VALUES ('first', 'First', 'Ada', '123456', ARRAY['physical', 'pdf', 'audio'], 1, 1, 30),
                    ('second', 'Ada collection', 'Turing', '222', ARRAY['pdf'], 0, 0, NULL),
                    ('third', 'Third', 'Other', '333', ARRAY['pdf'], 0, 0, NULL),
                    ('fourth', 'Fourth', 'Other', '444', ARRAY['audio'], 0, 0, NULL)",
            "INSERT INTO categories (id, name) VALUES ('science', 'Science')",
            "INSERT INTO book_categories (book_id, category_id) VALUES ('first', 'science'), ('second', 'science')",
            "INSERT INTO book_copies (id, book_id, format, copy_code) VALUES ('copy', 'first', 'physical', 'COPY-FIRST')",
        ] {
            db.query(sql).statement().await.unwrap();
        }
    }).await;
}

#[laravel::test]
async fn discovery_library_and_reading_stats_work_together(app: Application) {
    catalog_fixtures(&app).await;
    let result = app
        .get("/api/books/search?q=ada&category=science&format=audio&limit=1")
        .await
        .json();
    assert_eq!(result["meta"]["total"], 1, "{result}");
    assert_eq!(success(result)[0]["id"], "first");
    let result = app.get("/api/books/search?q=123456&offset=100").await.json();
    assert_eq!(result["meta"]["total"], 1, "{result}");
    assert_eq!(success(result), json!([]));
    assert_eq!(
        success(app.get("/api/books/search/suggestions?q=Ada").await.json())
            .as_array()
            .unwrap()
            .len(),
        2
    );
    assert_eq!(
        success(app.get("/api/books/first/similar").await.json())[0]["id"],
        "second"
    );
    assert_eq!(success(app.get("/api/categories").await.json())[0]["book_count"], 2);
    assert_eq!(
        success(app.get("/api/books/first").await.json())["categories"][0]["id"],
        "science"
    );

    let auth = register(&app, "reader@example.test").await;
    let other = register(&app, "other@example.test").await;
    let response = app
        .post("/api/books/first/reviews")
        .header("Authorization", &auth)
        .json(json!({"rating": 4, "content": "Good read"}))
        .await
        .json();
    assert_eq!(success(response)["rating"], 4);
    assert_eq!(
        success(app.get("/api/books/first/reviews").await.json())[0]["content"],
        "Good read"
    );

    let shelves = app
        .put("/api/users/library/first")
        .header("Authorization", &auth)
        .json(json!({"shelf_types": ["favorites", "saved", "saved"]}))
        .await
        .json();
    assert_eq!(success(shelves).as_array().unwrap().len(), 2);
    assert_eq!(
        success(
            app.get("/api/users/library?shelf_type=saved")
                .header("Authorization", &auth)
                .await
                .json()
        )[0]["book_id"],
        "first"
    );
    assert_eq!(
        success(
            app.get("/api/users/library")
                .header("Authorization", &other)
                .await
                .json()
        ),
        json!([])
    );
    success(
        app.delete("/api/users/library/first?shelf_type=saved")
            .header("Authorization", &auth)
            .await
            .json(),
    );
    let device = success(
        app.post("/api/users/devices")
            .header("Authorization", &auth)
            .json(json!({"platform":"android", "token":"push-token", "app_version":"1.0"}))
            .await
            .json(),
    );
    let device_path = format!("/api/users/devices/{}", device["id"].as_str().unwrap());
    assert_eq!(
        app.delete(&device_path).header("Authorization", &other).await.json()["status"]["code"],
        "NOT_FOUND"
    );
    success(app.delete(&device_path).header("Authorization", &auth).await.json());

    success(
        app.post("/api/users/reading-progress")
            .header("Authorization", &auth)
            .json(json!({"book_id":"first", "progress_percent":25.5, "duration_seconds":61}))
            .await
            .json(),
    );
    assert_eq!(
        success(
            app.get("/api/users/continue-reading")
                .header("Authorization", &auth)
                .await
                .json()
        )[0]["progress_percent"],
        25.5
    );
    success(
        app.post("/api/users/reading-progress")
            .header("Authorization", &auth)
            .json(json!({"book_id":"first", "status":"finished"}))
            .await
            .json(),
    );
    assert_eq!(
        success(
            app.get("/api/users/continue-reading")
                .header("Authorization", &auth)
                .await
                .json()
        ),
        json!([])
    );
    let today = app
        .scope(async || {
            db::default_connection()
                .unwrap()
                .query("SELECT CURRENT_DATE::text AS today")
                .select_one()
                .await
                .unwrap()
                .unwrap()
                .try_get::<String>("today")
                .unwrap()
        })
        .await;
    let stat = success(
        app.post("/api/users/stats")
            .header("Authorization", &auth)
            .json(json!({"date":today, "pages_read":25}))
            .await
            .json(),
    );
    assert_eq!(stat["reading_time_minutes"], 2);
    let goal = success(
        app.post("/api/users/goals")
            .header("Authorization", &auth)
            .json(json!({"type":"pages", "target_value":100, "period_start":today, "period_end":today}))
            .await
            .json(),
    );
    assert_eq!(goal["current_value"], 25);
    let path = format!("/api/users/goals/{}", goal["id"].as_str().unwrap());
    let updated = app
        .patch(&path)
        .header("Authorization", &auth)
        .json(json!({"target_value": 80}))
        .await
        .json();
    assert_eq!(success(updated)["target_value"], 80);
    let profile = success(
        app.get("/api/users/profile")
            .header("Authorization", &auth)
            .await
            .json(),
    );
    assert_eq!(profile["total_reading_time_minutes"], 2);
}

#[laravel::test]
async fn account_actions_are_expiring_single_use_and_revoke_sessions(app: Application) {
    let auth = register(&app, "account@example.test").await;
    success(
        app.post("/api/auth/forgot-password?platform=mobile")
            .json(json!({"email":"account@example.test"}))
            .await
            .json(),
    );
    success(
        app.post("/api/auth/resend-verification")
            .header("Authorization", &auth)
            .await
            .json(),
    );
    let change = app
        .post("/api/auth/change-password")
        .header("Authorization", &auth)
        .json(json!({"old_password":"the old password", "new_password":"new password"}))
        .await
        .json();
    assert_eq!(change["status"]["code"], "EMAIL_NOT_VERIFIED");
    app.scope(async || {
        let db = db::default_connection().unwrap();
        for action in ["reset-password", "verify-email"] {
            let affected = db
                .query("UPDATE account_action_tokens SET token_hash = $1 WHERE purpose = $2")
                .bind(hex::encode(Sha256::digest(action)))
                .bind(action)
                .statement()
                .await
                .unwrap();
            assert_eq!(affected.rows_affected(), 1);
        }
    })
    .await;
    let verify = json!({"token":"verify-email"});
    app.scope(async || {
        db::default_connection()
            .unwrap()
            .query("UPDATE account_action_tokens SET expires_at = now() WHERE purpose = 'verify-email'")
            .statement()
            .await
            .unwrap();
    })
    .await;
    assert_eq!(
        app.post("/api/auth/verify-email").json(&verify).await.json()["status"]["code"],
        "UNAUTHORIZED"
    );
    app.scope(async || {
        db::default_connection().unwrap()
            .query("UPDATE account_action_tokens SET expires_at = now() + interval '1 hour' WHERE purpose = 'verify-email'")
            .statement().await.unwrap();
    }).await;
    success(app.post("/api/auth/verify-email").json(&verify).await.json());
    assert_eq!(
        app.post("/api/auth/verify-email").json(&verify).await.json()["status"]["code"],
        "UNAUTHORIZED"
    );
    let reset = json!({"token":"reset-password", "new_password":"a reset password"});
    success(app.post("/api/auth/reset-password").json(&reset).await.json());
    assert_eq!(
        app.post("/api/auth/reset-password").json(&reset).await.json()["status"]["code"],
        "UNAUTHORIZED"
    );
    assert_eq!(
        app.get("/api/auth/me").header("Authorization", &auth).await.json()["status"]["code"],
        "UNAUTHORIZED"
    );
    let login = success(
        app.post("/api/auth/login")
            .json(json!({"email":"account@example.test", "password":"a reset password"}))
            .await
            .json(),
    );
    assert_eq!(login["user"]["email_verified"], true);
    let fresh = bearer(login["tokens"]["access_token"].as_str().unwrap());
    success(
        app.post("/api/auth/change-password")
            .header("Authorization", fresh)
            .json(json!({"old_password":"a reset password","new_password":"the changed password"}))
            .await
            .json(),
    );
}
