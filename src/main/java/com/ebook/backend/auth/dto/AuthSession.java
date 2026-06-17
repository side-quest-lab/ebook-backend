package com.ebook.backend.auth.dto;

import com.ebook.backend.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@AllArgsConstructor
@Schema(description = "Auth response containing tokens and the authenticated user profile")
public class AuthSession {

    @Schema(description = "OAuth2 token bundle from Keycloak")
    private TokenResponse tokens;

    @Schema(description = "Authenticated user profile")
    private UserResponse user;
}
