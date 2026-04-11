package com.ebook.backend.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Social login request with OAuth token")
public class SocialLoginRequest {
    @Schema(description = "OAuth ID token from social provider (Google/Apple)", example = "eyJhbGciOiJSUzI1NiIsImtpZCI6IjE...", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Auth token is required")
    private String authToken;
}
