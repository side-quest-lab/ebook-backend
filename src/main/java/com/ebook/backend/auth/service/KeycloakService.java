package com.ebook.backend.auth.service;

import com.ebook.backend.auth.dto.LoginRequest;
import com.ebook.backend.auth.dto.TokenResponse;
import reactor.core.publisher.Mono;

public interface KeycloakService {
    Mono<TokenResponse> authenticate(LoginRequest request);

    Mono<String> registerUser(String firstName, String lastName, String email);

    Mono<Void> setPassword(String userId, String password);

    Mono<Void> resetPasswordByEmail(String email, String newPassword);

    Mono<Void> markEmailVerifiedByEmail(String email);

    Mono<Boolean> isEmailVerifiedByEmail(String email);

    Mono<TokenResponse> refreshToken(String refreshToken);

    Mono<Void> logout(String refreshToken);
}
