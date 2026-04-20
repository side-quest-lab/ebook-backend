package com.ebook.backend.auth.service;

import com.ebook.backend.auth.dto.LoginRequest;
import com.ebook.backend.auth.dto.LoginResponse;
import reactor.core.publisher.Mono;

public interface KeycloakService {
    Mono<LoginResponse> authenticate(LoginRequest request);

    Mono<String> registerUser(String firstName, String lastName, String email);

    Mono<Void> setPassword(String userId, String password);

    Mono<LoginResponse> refreshToken(String refreshToken);

    Mono<Void> logout(String refreshToken);
}