package com.ebook.backend.common.api_response;

import lombok.Getter;

@Getter
public enum ApiResponseCode {
    SUCCESS("SUCCESS"),
    ERROR("ERROR"),
    NOT_FOUND("NOT_FOUND"),
    VALIDATION_ERROR("VALIDATION_ERROR"),
    UNAUTHORIZED("UNAUTHORIZED"),
    FORBIDDEN("FORBIDDEN"),
    EMAIL_NOT_VERIFIED("EMAIL_NOT_VERIFIED"),
    INVALID_REQUEST("INVALID_REQUEST"),
    INTERNAL_ERROR("INTERNAL_ERROR");

    private final String code;

    ApiResponseCode(String code) {
        this.code = code;
    }
}
