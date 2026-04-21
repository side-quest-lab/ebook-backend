package com.ebook.backend.auth.controller;

import com.ebook.backend.auth.dto.*;
import com.ebook.backend.auth.service.AuthService;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.user.entity.User;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Authentication APIs")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Mono<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request)
                .map(res -> ApiResponse.success(res, "Login successful"));
    }

    @PostMapping("/register")
    public Mono<ApiResponse<User>> register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request).map(res -> ApiResponse.success(res, "Register successful"));
    }

    @PostMapping("/refresh")
    public Mono<ApiResponse<TokenResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refreshToken(request)
                .map(res -> ApiResponse.success(res, "Token refreshed"));
    }

    @PostMapping("/logout")
    public Mono<ApiResponse<Void>> logout(@RequestBody RefreshTokenRequest request) {
        return authService.logout(request.getRefreshToken())
                .thenReturn(ApiResponse.success(null, "Logged out"));
    }
}