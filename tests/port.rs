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
