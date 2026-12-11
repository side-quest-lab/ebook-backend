use laravel::http::header::CONTENT_TYPE;
use laravel::prelude::*;
use serde_json::json;

pub fn routes(route: &mut Router) {
    route.get("/version", async || Json(json!({ "laravel": laravel::VERSION })));
    route.get("/openapi.json", async || {
        ([(CONTENT_TYPE, "application/json")], include_str!("../../openapi.json"))
    });
}
