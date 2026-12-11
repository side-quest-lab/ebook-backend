mod auth;
mod catalog;
pub(crate) mod envelope;

use laravel::http::header::CONTENT_TYPE;
use laravel::prelude::*;
use serde_json::json;

use envelope::ApiResponse;

pub fn routes(route: &mut Router) {
    route.get("/ping", async || ApiResponse::success("Pong").into_response());
    auth::routes(route);
    catalog::routes(route);
    route.get("/version", async || Json(json!({ "laravel": laravel::VERSION })));
    route.get("/openapi.json", async || {
        ([(CONTENT_TYPE, "application/json")], include_str!("../../openapi.json"))
    });
    route.get("/docs", async || {
        (
            [(CONTENT_TYPE, "text/html; charset=utf-8")],
            include_str!("../../resources/swagger-ui.html"),
        )
    });
}
