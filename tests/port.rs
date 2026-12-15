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
    for blank in ["", "%20%09"] {
        let result = app.get(format!("/api/books/search?q={blank}")).await.json();
        assert_eq!(result["status"]["code"], "INVALID_REQUEST");
        let suggestions = app.get(format!("/api/books/search/suggestions?q={blank}")).await.json();
        assert_eq!(success(suggestions), json!([]));
    }
    let unfiltered = app.get("/api/books?category=%20&format=%20&status=%20").await.json();
    assert_eq!(unfiltered["meta"]["total"], 4);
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
    let review = json!({"rating": 4, "content": "Good read"});
    let anonymous = app.post("/api/books/first/reviews").json(&review).await.json();
    assert_eq!(anonymous["status"]["code"], "UNAUTHORIZED");
    let response = app
        .post("/api/books/first/reviews")
        .header("Authorization", &auth)
        .json(&review)
        .await
        .json();
    assert_eq!(success(response)["rating"], 4);
    let duplicate = app
        .post("/api/books/first/reviews")
        .header("Authorization", &auth)
        .json(&review)
        .await
        .json();
    assert_eq!(duplicate["status"]["code"], "INVALID_REQUEST");
    let book = success(app.get("/api/books/first").await.json());
    assert_eq!(book["rating_count"], 1);
    assert_eq!(book["rating"].as_f64(), Some(4.0));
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
    let blank_shelf = app
        .get("/api/users/library?shelf_type=%20")
        .header("Authorization", &auth)
        .await
        .json();
    assert_eq!(blank_shelf["meta"]["total"], 1);
    success(
        app.delete("/api/users/library/first?shelf_type=%20")
            .header("Authorization", &auth)
            .await
            .json(),
    );
    assert_eq!(
        success(
            app.get("/api/users/library")
                .header("Authorization", &auth)
                .await
                .json()
        ),
        json!([])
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
    for (book_id, status) in [("first", "finished"), ("second", "abandoned")] {
        success(
            app.post("/api/users/reading-progress")
                .header("Authorization", &auth)
                .json(json!({"book_id":book_id, "status":status}))
                .await
                .json(),
        );
    }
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
    let future = app
        .scope(async || {
            db::default_connection()
                .unwrap()
                .query("SELECT (CURRENT_DATE + 1)::text AS tomorrow")
                .select_one()
                .await
                .unwrap()
                .unwrap()
                .try_get::<String>("tomorrow")
                .unwrap()
        })
        .await;
    success(
        app.post("/api/users/stats")
            .header("Authorization", &auth)
            .json(json!({"date":future, "pages_read":10}))
            .await
            .json(),
    );
    let profile = success(
        app.get("/api/users/profile")
            .header("Authorization", &auth)
            .await
            .json(),
    );
    assert_eq!(profile["total_reading_time_minutes"], 2);
    assert_eq!(profile["current_streak"], 1);
    assert_eq!(profile["longest_streak"], 1);
}

#[laravel::test]
async fn profile_patch_clears_explicit_nulls_and_preserves_omitted_fields(app: Application) {
    let url = "/api/users/profile";
    let anonymous = app.patch(url).json(json!({"bio": null})).await.json();
    assert_eq!(anonymous["status"]["code"], "UNAUTHORIZED");

    let auth = register(&app, "profile@example.test").await;
    let invalid = app
        .patch(url)
        .header("Authorization", &auth)
        .json(json!({"phone": "1".repeat(51)}))
        .await
        .json();
    assert_eq!(invalid["status"]["code"], "VALIDATION_ERROR");
    assert!(invalid["data"]["phone"].is_string());

    let updated = success(
        app.patch(url)
            .header("Authorization", &auth)
            .json(json!({"bio": "Reader", "phone": "123"}))
            .await
            .json(),
    );
    assert_eq!(updated["bio"], "Reader");
    assert_eq!(updated["phone"], "123");

    for (input, expected_phone) in [
        (json!({"bio": null}), json!("123")),
        (json!({"phone": " "}), Value::Null),
    ] {
        let updated = success(app.patch(url).header("Authorization", &auth).json(input).await.json());
        assert_eq!(updated["bio"], Value::Null);
        assert_eq!(updated["phone"], expected_phone);
    }

    let profile = success(app.get(url).header("Authorization", &auth).await.json());
    assert_eq!(profile["bio"], Value::Null);
    assert_eq!(profile["phone"], Value::Null);
}

#[laravel::test]
async fn checkout_respects_limits_and_notification_preferences(app: Application) {
    catalog_fixtures(&app).await;
    let first = register(&app, "first@example.test").await;
    let second = register(&app, "second@example.test").await;
    let body = json!({"book_id":"first", "format_type":"physical"});
    let response = app
        .post("/api/borrows")
        .header("Authorization", &first)
        .json(&body)
        .await
        .json();
    assert_eq!(response["status"]["code"], "EMAIL_NOT_VERIFIED", "{response}");
    app.scope(async || {
        db::default_connection()
            .unwrap()
            .query("UPDATE users SET email_verified_at = now()")
            .statement()
            .await
            .unwrap();
    })
    .await;
    let first_result = app.post("/api/borrows").header("Authorization", &first).json(&body);
    let second_result = app.post("/api/borrows").header("Authorization", &second).json(&body);
    let (first_result, second_result) = tokio::join!(async { first_result.await.json() }, async {
        second_result.await.json()
    });
    let (winner, loser, win_auth, lose_auth) = if first_result["status"]["code"] == "SUCCESS" {
        (first_result, second_result, &first, &second)
    } else {
        (second_result, first_result, &second, &first)
    };
    assert_eq!(loser["status"]["code"], "INVALID_REQUEST", "{loser}");
    let borrowed = success(winner);
    assert_eq!(borrowed["available_copies"], 0);
    let id = borrowed["id"].as_str().unwrap();
    assert_eq!(
        app.get(format!("/api/borrows/{id}"))
            .header("Authorization", lose_auth)
            .await
            .json()["status"]["code"],
        "NOT_FOUND"
    );
    let notification = app
        .get("/api/notifications")
        .header("Authorization", win_auth)
        .await
        .json();
    assert_eq!(notification["meta"]["unread_count"], 1);
    let notice = success(notification);
    let notice_path = format!("/api/notifications/{}", notice[0]["id"].as_str().unwrap());
    let mark_path = format!("{notice_path}/read");
    let unauthorized = app.patch(&mark_path).header("Authorization", lose_auth).await.json();
    assert_eq!(unauthorized["status"]["code"], "NOT_FOUND");
    let unauthorized = app.delete(&notice_path).header("Authorization", lose_auth).await.json();
    assert_eq!(unauthorized["status"]["code"], "NOT_FOUND");
    assert_eq!(
        success(app.patch(&mark_path).header("Authorization", win_auth).await.json())["is_read"],
        true
    );
    success(
        app.post("/api/notifications/read-all")
            .header("Authorization", win_auth)
            .await
            .json(),
    );
    success(app.delete(&notice_path).header("Authorization", win_auth).await.json());
    assert_eq!(
        success(
            app.get("/api/notifications/unread-count")
                .header("Authorization", win_auth)
                .await
                .json()
        )["count"],
        0
    );
    let renew_path = format!("/api/borrows/{id}/renew");
    assert_eq!(
        success(app.post(&renew_path).header("Authorization", win_auth).await.json())["renewal_count"],
        1
    );
    assert_eq!(
        app.post(&renew_path).header("Authorization", win_auth).await.json()["status"]["code"],
        "INVALID_REQUEST"
    );
    let return_path = format!("/api/borrows/{id}/return");
    assert_eq!(
        success(app.post(&return_path).header("Authorization", win_auth).await.json())["available_copies"],
        1
    );

    success(
        app.patch("/api/notifications/preferences")
            .header("Authorization", lose_auth)
            .json(json!({"type":"borrow_approved", "enabled":false}))
            .await
            .json(),
    );
    let preferences = success(
        app.get("/api/notifications/preferences")
            .header("Authorization", lose_auth)
            .await
            .json(),
    );
    assert_eq!(preferences, json!([{"type":"borrow_approved", "enabled":false}]));
    for (book_id, format) in [("first", "physical"), ("second", "pdf"), ("fourth", "audio")] {
        success(
            app.post("/api/borrows")
                .header("Authorization", lose_auth)
                .json(json!({"book_id":book_id, "format_type":format}))
                .await
                .json(),
        );
    }
    assert_eq!(
        success(
            app.get("/api/borrows/limits")
                .header("Authorization", lose_auth)
                .await
                .json()
        )["current_digital_borrows"],
        2
    );
    let capped = app
        .post("/api/borrows")
        .header("Authorization", lose_auth)
        .json(json!({"book_id":"third", "format_type":"pdf"}))
        .await
        .json();
    assert_eq!(capped["status"]["code"], "INVALID_REQUEST");
    assert_eq!(
        success(
            app.get("/api/notifications/unread-count")
                .header("Authorization", lose_auth)
                .await
                .json()
        )["count"],
        0
    );
}

#[laravel::test]
async fn checkout_enforces_each_format_cap_independently(app: Application) {
    catalog_fixtures(&app).await;
    let auth = register(&app, "limits@example.test").await;
    app.scope(async || {
        let db = db::default_connection().unwrap();
        for sql in [
            "UPDATE users SET email_verified_at = now()",
            "UPDATE membership_limits SET max_total_borrows = 12 WHERE tier = 'FREE'",
            "UPDATE books SET total_copies = 3, available_copies = 3 WHERE id = 'first'",
            "INSERT INTO book_copies (book_id, format) VALUES ('first', 'physical'), ('first', 'physical')",
        ] {
            db.query(sql).statement().await.unwrap();
        }
    })
    .await;

    for (format, cap) in [("physical", 2), ("pdf", 3)] {
        let checkout = json!({"book_id":"first", "format_type":format});
        for _ in 0..cap {
            success(
                app.post("/api/borrows")
                    .header("Authorization", &auth)
                    .json(&checkout)
                    .await
                    .json(),
            );
        }
        let over_cap = app
            .post("/api/borrows")
            .header("Authorization", &auth)
            .json(&checkout)
            .await
            .json();
        assert_eq!(over_cap["status"]["code"], "INVALID_REQUEST");
    }
    let active = success(
        app.get("/api/borrows/active")
            .header("Authorization", &auth)
            .await
            .json(),
    );
    assert_eq!(active.as_array().unwrap().len(), 5);
    let history = app
        .get("/api/borrows?status=%20")
        .header("Authorization", &auth)
        .await
        .json();
    assert_eq!(history["meta"]["total"], 5);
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

#[laravel::test]
async fn public_recovery_requests_are_throttled(app: Application) {
    register(&app, "throttle@example.test").await;
    for route in [
        "/api/auth/forgot-password?platform=mobile",
        "/api/auth/resend-verification",
    ] {
        let email = json!({"email": "throttle@example.test"});
        for _ in 0..4 {
            success(app.post(route).json(&email).await.json());
        }
        let throttled = app.post(route).json(&email).await;
        throttled.assert_ok();
        assert_eq!(throttled.json()["status"]["code"], "ERROR");
        assert!(
            throttled
                .header("retry-after")
                .and_then(|value| value.parse::<u64>().ok())
                .is_some_and(|seconds| seconds > 0)
        );
    }
    app.scope(async || {
        let row = db::default_connection()
            .unwrap()
            .query("SELECT count(*) AS count FROM account_action_tokens")
            .select_one()
            .await
            .unwrap()
            .unwrap();
        assert_eq!(row.try_get::<i64>("count").unwrap(), 2);
    })
    .await;
}

#[laravel::test]
async fn r2_signing_requires_an_admin_for_uploads(app: Application) {
    catalog_fixtures(&app).await;
    app.scope(async || {
        db::default_connection()
            .unwrap()
            .query("UPDATE books SET audio_key = 'audio/first/' WHERE id = 'first'")
            .statement()
            .await
            .unwrap();
    })
    .await;
    let auth = register(&app, "media@example.test").await;
    let route = "/api/admin/books/first/audio?chapter_id=2";
    let forbidden = app.post(route).header("Authorization", &auth).await;
    forbidden.assert_status(403);
    assert_eq!(forbidden.json()["status"]["code"], "FORBIDDEN");
    let chapters = success(
        app.get("/api/books/first/chapters")
            .header("Authorization", &auth)
            .await
            .json(),
    );
    assert_eq!(chapters.as_array().unwrap().len(), 2);
    assert_eq!(chapters[0]["audio_key"], "audio/first/1.mp3");
    let audio = success(
        app.get("/api/books/first/audio/1")
            .header("Authorization", &auth)
            .await
            .json(),
    );
    assert!(audio["url"].as_str().unwrap().contains("/audio/first/1.mp3?"));
    assert_eq!(
        app.get("/api/books/first/audio/3")
            .header("Authorization", &auth)
            .await
            .json()["status"]["code"],
        "NOT_FOUND"
    );
    let download = success(
        app.get("/api/books/first/pdf")
            .header("Authorization", &auth)
            .await
            .json(),
    );
    let url = download["url"].as_str().unwrap();
    assert!(
        url.contains("/ebook-test/pdfs/first/book.pdf") && url.contains("X-Amz-Signature="),
        "{url}"
    );
    app.scope(async || {
        db::default_connection()
            .unwrap()
            .query("UPDATE users SET role = 'ADMIN'")
            .statement()
            .await
            .unwrap();
    })
    .await;
    let upload = success(app.post(route).header("Authorization", &auth).await.json());
    assert_eq!(upload["method"], "PUT");
    assert_eq!(upload["headers"]["content-type"], "audio/mpeg");
    assert_eq!(upload["key"], "audio/first/2.mp3");
    assert!(upload["url"].as_str().unwrap().contains("X-Amz-Signature="));
}
