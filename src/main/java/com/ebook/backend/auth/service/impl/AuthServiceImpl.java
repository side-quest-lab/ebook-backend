package com.ebook.backend.auth.service.impl;

import com.ebook.backend.auth.dto.*;
import com.ebook.backend.auth.service.AuthService;
import com.ebook.backend.auth.service.KeycloakService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final KeycloakService keycloakService;

    @Override
    public Mono<TokenResponse> login(LoginRequest request) {
        return keycloakService.authenticate(request);
    }

    @Override
    public void register(RegisterRequest request) {
        keycloakService.registerUser(request.getFirstName(), request.getLastName(), request.getEmail())
                .flatMap(userId -> keycloakService.setPassword(userId, request.getPassword()));
    }

    @Override
    public Mono<TokenResponse> refreshToken(RefreshTokenRequest request) {
        return keycloakService.refreshToken(request.getRefreshToken());
    }

    @Override
    public Mono<Void> logout(String refreshToken) {
        return keycloakService.logout(refreshToken);
    }
}
