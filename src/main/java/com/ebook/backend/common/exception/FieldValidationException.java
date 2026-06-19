package com.ebook.backend.common.exception;

import java.util.Collections;
import java.util.Map;

public class FieldValidationException extends RuntimeException {

    private final Map<String, String> fieldErrors;

    public FieldValidationException(Map<String, String> fieldErrors) {
        super("Validation failed");
        this.fieldErrors = fieldErrors;
    }

    public FieldValidationException(String field, String message) {
        this(Collections.singletonMap(field, message));
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
