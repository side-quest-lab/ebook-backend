package com.ebook.backend.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Request to verify an email via token")
public class VerifyEmailRequest {

    @NotBlank(message = "Token is required")
    private String token;
}
