package com.ebook.backend.auth.exception;

public class InvalidCredentialsException extends RuntimeException {
    private final String message;

    public InvalidCredentialsException(String message) {
        super(message);
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
