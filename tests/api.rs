use laravel::testing::prelude::*;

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
