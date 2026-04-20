package com.ebook.backend.auth.controller;

import com.ebook.backend.auth.dto.*;
import com.ebook.backend.auth.service.AuthService;
import com.ebook.backend.common.api_response.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Authentication APIs")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Mono<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request)
                .map(res -> ApiResponse.success(res, "Login successful"));
    }

    @PostMapping("/register")
    public Mono<ApiResponse<Void>> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return Mono.just(ApiResponse.success(null, "Register successful"));
    }

    @PostMapping("/refresh")
    public Mono<ApiResponse<LoginResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refreshToken(request)
                .map(res -> ApiResponse.success(res, "Token refreshed"));
    }

    @PostMapping("/logout")
    public Mono<ApiResponse<Void>> logout(@RequestBody RefreshTokenRequest request) {
        return authService.logout(request.getRefreshToken())
                .thenReturn(ApiResponse.success(null, "Logged out"));
    }
}