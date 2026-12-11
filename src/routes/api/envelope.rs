use std::time::{SystemTime, UNIX_EPOCH};

use laravel::http::header::CACHE_CONTROL;
use laravel::http::{IntoResponse, Response, StatusCode};
use laravel::prelude::Json;
use serde::Serialize;
use serde_json::Value;

#[derive(Serialize)]
pub(super) struct ApiResponse {
    status: ApiStatus,
    #[serde(skip_serializing_if = "Value::is_null")]
    data: Value,
    #[serde(skip_serializing_if = "Value::is_null")]
    meta: Value,
}

#[derive(Serialize)]
struct ApiStatus {
    code: &'static str,
    message: String,
    request_id: String,
    request_time: u128,
}

impl ApiResponse {
    pub(super) fn success(data: impl Into<Value>) -> Self {
        Self::new("SUCCESS", "Success", data.into(), Value::Null)
    }

    pub(super) fn error(code: &'static str, message: impl Into<String>) -> Self {
        Self::new(code, message, Value::Null, Value::Null)
    }

    pub(super) fn with_meta(data: Value, meta: Value) -> Self {
        Self::new("SUCCESS", "Success", data, meta)
    }

    fn new(code: &'static str, message: impl Into<String>, data: Value, meta: Value) -> Self {
        Self {
            status: ApiStatus {
                code,
                message: message.into(),
                request_id: laravel::str::uuid().to_string(),
                request_time: SystemTime::now()
                    .duration_since(UNIX_EPOCH)
                    .unwrap_or_default()
                    .as_millis(),
            },
            data,
            meta,
        }
    }
}

pub(crate) fn configure_errors(errors: &mut laravel::errors::Errors) {
    errors.respond(|response, error, request| {
        if !request.uri().path().starts_with("/api/") {
            return response;
        }
        if let Some(invalid) = error.downcast_ref::<laravel::validation::InvalidInput>() {
            let fields: serde_json::Map<String, Value> = invalid
                .errors()
                .iter()
                .filter_map(|(field, messages)| {
                    messages
                        .first()
                        .map(|message| (field.clone(), Value::from(message.clone())))
                })
                .collect();
            return ApiResponse::new("VALIDATION_ERROR", "Validation failed", fields.into(), Value::Null)
                .into_response();
        }
        let (code, message) = match response.status() {
            StatusCode::UNAUTHORIZED => ("UNAUTHORIZED", "Unauthorized"),
            StatusCode::FORBIDDEN => ("FORBIDDEN", "Forbidden"),
            StatusCode::NOT_FOUND => ("NOT_FOUND", "Not found"),
            StatusCode::TOO_MANY_REQUESTS => ("ERROR", "Too many attempts"),
            status if status.is_client_error() => ("INVALID_REQUEST", "Invalid request"),
            status if status.is_server_error() => ("INTERNAL_ERROR", "Internal server error"),
            _ => return response,
        };
        let mut mapped = ApiResponse::error(code, message).into_response();
        if let Some(retry_after) = response.headers().get("retry-after") {
            mapped.headers_mut().insert("retry-after", retry_after.clone());
        }
        mapped
    });
}

impl IntoResponse for ApiResponse {
    fn into_response(self) -> Response {
        let status = match self.status.code {
            "FORBIDDEN" => StatusCode::FORBIDDEN,
            _ => StatusCode::OK,
        };
        (status, [(CACHE_CONTROL, "no-store")], Json(self)).into_response()
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn preserves_flutter_pagination_and_validation_fields() {
        let page = ApiResponse::new(
            "SUCCESS",
            "Success",
            json!([]),
            json!({"total": 0, "limit": 20, "offset": 0, "unread_count": 0}),
        );
        let error = ApiResponse::new(
            "VALIDATION_ERROR",
            "Validation failed",
            json!({"first_name": "First name is required"}),
            Value::Null,
        );
        let page = serde_json::to_value(page).unwrap();
        let error = serde_json::to_value(error).unwrap();

        assert_eq!(
            page["meta"],
            json!({"total": 0, "limit": 20, "offset": 0, "unread_count": 0})
        );
        assert_eq!(error["status"]["code"], "VALIDATION_ERROR");
        assert_eq!(error["data"], json!({"first_name": "First name is required"}));
        assert!(error.get("meta").is_none());
    }
}
