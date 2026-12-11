use laravel::testing::prelude::*;

#[laravel::test]
async fn ping_uses_the_flutter_response_envelope(app: Application) {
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
    assert!(body["status"]["request_time"].as_u64().unwrap() >= 1_700_000_000_000);
    assert!(body.get("meta").is_none());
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
