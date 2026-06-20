package com.ebook.backend.common.exception;

import com.ebook.backend.auth.exception.InvalidCredentialsException;
import com.ebook.backend.auth.exception.UserAlreadyExistsException;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.common.api_response.ApiResponseCode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Order(-2)
public class GlobalExceptionHandler {

    @ExceptionHandler(UserAlreadyExistsException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleUserAlreadyExists(
            UserAlreadyExistsException ex,
            ServerWebExchange exchange) {
        ApiResponse<Void> response = ApiResponse.error(
            ApiResponseCode.VALIDATION_ERROR,
            ex.getMessage()
        );
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(NotFoundException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleNotFound(
            NotFoundException ex,
            ServerWebExchange exchange) {
        ApiResponse<Void> response = ApiResponse.error(ApiResponseCode.NOT_FOUND, ex.getMessage());
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(FieldValidationException.class)
    public Mono<ResponseEntity<ApiResponse<Map<String, String>>>> handleFieldValidation(
            FieldValidationException ex,
            ServerWebExchange exchange) {
        ApiResponse<Map<String, String>> response = ApiResponse.error(
                ApiResponseCode.VALIDATION_ERROR,
                "Validation failed",
                ex.getFieldErrors()
        );
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleInvalidCredentials(
            InvalidCredentialsException ex,
            ServerWebExchange exchange) {
        ApiResponse<Void> response = ApiResponse.error(
            ApiResponseCode.UNAUTHORIZED,
            ex.getMessage()
        );
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(UnauthorizedException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleUnauthorizedException(
            UnauthorizedException ex,
            ServerWebExchange exchange) {
        ApiResponse<Void> response = ApiResponse.error(ApiResponseCode.UNAUTHORIZED, ex.getMessage());
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public Mono<ResponseEntity<ApiResponse<Map<String, String>>>> handleIllegalArgumentException(
            IllegalArgumentException ex,
            ServerWebExchange exchange) {
        Map<String, String> errorDetails = new HashMap<>();
        errorDetails.put("error", ex.getMessage());
        ApiResponse<Map<String, String>> response = ApiResponse.error(
            ApiResponseCode.INVALID_REQUEST,
            ex.getMessage(),
            errorDetails
        );
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleAccessDeniedException(
            AccessDeniedException ex,
            ServerWebExchange exchange) {
        String message = ex.getMessage() != null ? ex.getMessage() : "Access denied";
        ApiResponse<Void> response = ApiResponse.error(ApiResponseCode.FORBIDDEN, message);
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(EmailNotVerifiedException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleEmailNotVerified(
            EmailNotVerifiedException ex,
            ServerWebExchange exchange) {
        ApiResponse<Void> response = ApiResponse.error(
            ApiResponseCode.EMAIL_NOT_VERIFIED,
            ex.getMessage()
        );
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleBadCredentialsException(
            BadCredentialsException ex,
            ServerWebExchange exchange) {
        ApiResponse<Void> response = ApiResponse.error(ApiResponseCode.UNAUTHORIZED, "Invalid credentials");
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public Mono<ResponseEntity<ApiResponse<Map<String, String>>>> handleWebExchangeBindException(
            WebExchangeBindException ex,
            ServerWebExchange exchange) {
        Map<String, String> errors = new HashMap<>();
        ex.getFieldErrors().forEach(error -> {
            errors.put(error.getField(), error.getDefaultMessage());
        });
        ApiResponse<Map<String, String>> response = ApiResponse.error(
            ApiResponseCode.VALIDATION_ERROR,
            "Validation failed",
            errors
        );
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Mono<ResponseEntity<ApiResponse<Map<String, String>>>> handleValidationExceptions(
            MethodArgumentNotValidException ex,
            ServerWebExchange exchange) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> {
            errors.put(error.getField(), error.getDefaultMessage());
        });
        ApiResponse<Map<String, String>> response = ApiResponse.error(
            ApiResponseCode.VALIDATION_ERROR,
            "Validation failed",
            errors
        );
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public Mono<ResponseEntity<ApiResponse<Map<String, String>>>> handleConstraintViolationException(
            ConstraintViolationException ex,
            ServerWebExchange exchange) {
        Map<String, String> errors = new HashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String property = violation.getPropertyPath().toString();
            String message = violation.getMessage();
            errors.put(property, message);
        }
        ApiResponse<Map<String, String>> response = ApiResponse.error(
            ApiResponseCode.VALIDATION_ERROR,
            "Validation failed",
            errors
        );
        return Mono.just(ResponseEntity.ok(response));
    }

    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleGlobalException(
            Exception ex,
            ServerWebExchange exchange) {
        ApiResponse<Void> response = ApiResponse.error(
            ApiResponseCode.INTERNAL_ERROR,
            "An unexpected error occurred"
        );
        return Mono.just(ResponseEntity.ok(response));
    }
}
