package com.ebook.backend.auth.service;

import com.ebook.backend.auth.dto.*;
import reactor.core.publisher.Mono;

public interface AuthService {

    Mono<LoginResponse> login(LoginRequest request);

    void register(RegisterRequest request);

    Mono<LoginResponse> refreshToken(RefreshTokenRequest request);

    Mono<Void> logout(String refreshToken);
}