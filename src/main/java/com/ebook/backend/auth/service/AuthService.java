package com.ebook.backend.auth.service;

import com.ebook.backend.auth.dto.*;
import com.ebook.backend.user.dto.UserResponse;
import reactor.core.publisher.Mono;

public interface AuthService {

    Mono<TokenResponse> login(LoginRequest request);

    Mono<UserResponse> register(RegisterRequest request);

    Mono<UserResponse> me(String userId);

    Mono<TokenResponse> refreshToken(RefreshTokenRequest request);

    Mono<Void> logout(String refreshToken);
}
