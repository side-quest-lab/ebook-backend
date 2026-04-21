package com.ebook.backend.auth.service;

import com.ebook.backend.auth.dto.*;
import com.ebook.backend.user.entity.User;
import reactor.core.publisher.Mono;

public interface AuthService {

    Mono<TokenResponse> login(LoginRequest request);

    Mono<User> register(RegisterRequest request);

    Mono<TokenResponse> refreshToken(RefreshTokenRequest request);

    Mono<Void> logout(String refreshToken);
}
