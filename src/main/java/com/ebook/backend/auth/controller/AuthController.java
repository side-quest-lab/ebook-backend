package com.ebook.backend.auth.controller;

import com.ebook.backend.auth.dto.*;
import com.ebook.backend.auth.service.AuthService;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Authentication APIs")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Mono<ApiResponse<AuthSession>> login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request)
                .map(res -> ApiResponse.success(res, "Login successful"));
    }

    @PostMapping("/register")
    public Mono<ApiResponse<AuthSession>> register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request).map(res -> ApiResponse.success(res, "Register successful"));
    }

    @PostMapping("/refresh")
    public Mono<ApiResponse<TokenResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refreshToken(request)
                .map(res -> ApiResponse.success(res, "Token refreshed"));
    }

    @GetMapping("/me")
    @SecurityRequirement(name="bearerAuth")
    public Mono<ApiResponse<UserResponse>> me(@AuthenticationPrincipal Jwt jwt) {
        boolean emailVerified = Boolean.TRUE.equals(jwt.getClaim("email_verified"));
        return authService.me(jwt.getSubject(), emailVerified)
                .map(res -> ApiResponse.success(res, "Current user fetched"));
    }

    @PostMapping("/change-password")
    @SecurityRequirement(name = "bearerAuth")
    public Mono<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request) {
        boolean emailVerified = Boolean.TRUE.equals(jwt.getClaim("email_verified"));
        return authService.changePassword(jwt.getSubject(), emailVerified, request);
    }

    @PostMapping("/logout")
    public Mono<ApiResponse<Void>> logout(@RequestBody RefreshTokenRequest request) {
        return authService.logout(request.getRefreshToken())
                .thenReturn(ApiResponse.success(null, "Logged out"));
    }

    @PostMapping("/forgot-password")
    public Mono<ApiResponse<Void>> forgotPassword(
            @RequestParam(value = "platform", required = false) String platform,
            @Valid @RequestBody ForgotPasswordRequest request) {
        return authService.forgotPassword(platform, request);
    }

    @PostMapping("/reset-password")
    public Mono<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return authService.resetPassword(request);
    }

    @PostMapping("/verify-email")
    public Mono<ApiResponse<Void>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        return authService.verifyEmail(request);
    }

    @PostMapping("/resend-verification")
    public Mono<ApiResponse<Void>> resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        return authService.resendVerification(request);
    }
}
