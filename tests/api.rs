use laravel::testing::prelude::*;

#[laravel::test]
async fn ping_uses_the_flutter_response_envelope(app: Application) {
    app.travel_to("2026-12-01T00:00:00.123Z".parse::<laravel::time::Timestamp>().unwrap());
    let response = app.get("/api/ping").await;
    response.assert_ok();
    let body = response.json();
    assert_eq!(body["data"], "Pong");
    assert_eq!(body["status"]["code"], "SUCCESS");
    assert_eq!(body["status"]["message"], "Success");
    assert!(
        body["status"]["request_id"]
            .as_str()
            .unwrap()
            .parse::<laravel::str::Uuid>()
            .is_ok()
    );
    assert_eq!(body["status"]["request_time"], 1_796_083_200_123_i64);
    assert!(body.get("meta").is_none());
}

#[laravel::test]
async fn bearer_session_rotates_and_can_be_revoked(app: Application) {
    let registration = app
        .post("/api/auth/register")
        .json(json!({
            "first_name": "Ada",
            "last_name": "Lovelace",
            "email": "ada@example.test",
            "password": "long-password"
        }))
        .await;
    registration.assert_ok();
    let body = registration.json();
    assert_eq!(body["status"]["code"], "SUCCESS", "{body}");
    assert_eq!(body["data"]["user"]["first_name"], "Ada");
    assert_eq!(body["data"]["user"]["email_verified"], false);
    let access = body["data"]["tokens"]["access_token"].as_str().unwrap();
    let refresh = body["data"]["tokens"]["refresh_token"].as_str().unwrap();
    let user = app
        .get("/api/auth/me")
        .header("Authorization", format!("Bearer {access}"))
        .await;
    assert_eq!(user.json()["data"]["email"], "ada@example.test");
    app.scope(async || {
        laravel::db::default_connection()
            .unwrap()
            .query("UPDATE api_sessions SET access_expires_at = now()")
            .statement()
            .await
            .unwrap();
    })
    .await;
    let expired = app
        .get("/api/auth/me")
        .header("Authorization", format!("Bearer {access}"))
        .await;
    expired.assert_ok();
    assert_eq!(expired.json()["status"]["code"], "UNAUTHORIZED");

    let rotated = app
        .post("/api/auth/refresh")
        .json(json!({ "refresh_token": refresh }))
        .await
        .json();
    let new_access = rotated["data"]["access_token"].as_str().unwrap();
    let new_refresh = rotated["data"]["refresh_token"].as_str().unwrap();
    assert_ne!(access, new_access);
    assert_ne!(refresh, new_refresh);
    let stale_access = app
        .get("/api/auth/me")
        .header("Authorization", format!("Bearer {access}"))
        .await;
    stale_access.assert_ok();
    assert_eq!(stale_access.json()["status"]["code"], "UNAUTHORIZED");
    let replay = app
        .post("/api/auth/refresh")
        .json(json!({ "refresh_token": refresh }))
        .await;
    assert_eq!(replay.json()["status"]["code"], "UNAUTHORIZED");

    app.post("/api/auth/logout")
        .json(json!({ "refresh_token": new_refresh }))
        .await
        .assert_ok();
    let revoked = app
        .get("/api/auth/me")
        .header("Authorization", format!("Bearer {new_access}"))
        .await;
    assert_eq!(revoked.json()["status"]["code"], "UNAUTHORIZED");
    app.scope(async || {
        laravel::db::default_connection()
            .unwrap()
            .query("UPDATE users SET email = 'Ada@Example.TEST' WHERE email = 'ada@example.test'")
            .statement()
            .await
            .unwrap();
    })
    .await;
    let login = app
        .post("/api/auth/login")
        .json(json!({ "email": "ADA@example.test", "password": "long-password" }))
        .await;
    assert_eq!(login.json()["status"]["code"], "SUCCESS");
    let session = login.json();
    app.scope(async || {
        laravel::db::default_connection()
            .unwrap()
            .query("UPDATE api_sessions SET refresh_expires_at = now()")
            .statement()
            .await
            .unwrap();
    })
    .await;
    let expired_refresh = app
        .post("/api/auth/refresh")
        .json(json!({"refresh_token": session["data"]["tokens"]["refresh_token"]}))
        .await;
    assert_eq!(expired_refresh.json()["status"]["code"], "UNAUTHORIZED");
}

#[laravel::test]
async fn auth_reports_validation_errors_in_the_envelope(app: Application) {
    let invalid = app.post("/api/auth/login").json(json!({ "email": "invalid" })).await;
    invalid.assert_ok();
    assert_eq!(invalid.json()["status"]["code"], "VALIDATION_ERROR");
    assert!(invalid.json()["data"]["email"].is_string());
}

#[laravel::test]
async fn the_api_reports_laravels_version(app: Application) {
    app.get("/api/version")
        .await
        .assert_ok()
        .assert_json(json!({ "laravel": laravel::VERSION }));
}

#[laravel::test]
async fn the_api_serves_its_openapi_document(app: Application) {
    let response = app.get("/api/openapi.json").await;
    response.assert_ok().assert_header("content-type", "application/json");

    let document = response.json();
    assert!(
        document["openapi"]
            .as_str()
            .is_some_and(|version| version.starts_with("3.1."))
    );
    assert!(document["paths"]["/up"]["get"]["responses"]["503"].is_object());
    assert_eq!(
        document["paths"]["/api/version"]["get"]["responses"]["200"]["content"]["application/json"]["schema"]["required"],
        json!(["laravel"])
    );
}

#[laravel::test]
async fn swagger_ui_uses_the_local_openapi_document(app: Application) {
    app.get("/api/docs")
        .await
        .assert_ok()
        .assert_header("content-type", "text/html; charset=utf-8")
        .assert_see("SwaggerUIBundle")
        .assert_see("./openapi.json");
}
