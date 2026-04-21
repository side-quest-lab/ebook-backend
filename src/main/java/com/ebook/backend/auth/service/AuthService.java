package com.ebook.backend.auth.service;

import com.ebook.backend.auth.dto.*;
import reactor.core.publisher.Mono;

public interface AuthService {

    Mono<TokenResponse> login(LoginRequest request);

    void register(RegisterRequest request);

    Mono<TokenResponse> refreshToken(RefreshTokenRequest request);

    Mono<Void> logout(String refreshToken);
}
