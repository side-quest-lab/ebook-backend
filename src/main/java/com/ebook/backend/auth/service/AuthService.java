package com.ebook.backend.auth.service;

import com.ebook.backend.auth.dto.*;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.user.dto.UserResponse;
import reactor.core.publisher.Mono;

public interface AuthService {

    Mono<AuthSession> login(LoginRequest request);

    Mono<AuthSession> register(RegisterRequest request);

    Mono<UserResponse> me(String userId, boolean emailVerified);

    Mono<TokenResponse> refreshToken(RefreshTokenRequest request);

    Mono<Void> logout(String refreshToken);

    Mono<ApiResponse<Void>> forgotPassword(String platform, ForgotPasswordRequest request);

    Mono<ApiResponse<Void>> resetPassword(ResetPasswordRequest request);

    Mono<ApiResponse<Void>> changePassword(String userId, boolean emailVerified, ChangePasswordRequest request);

    Mono<ApiResponse<Void>> verifyEmail(VerifyEmailRequest request);

    Mono<ApiResponse<Void>> resendVerification(ResendVerificationRequest request);
}
