package com.ebook.backend.auth.service.impl;

import com.ebook.backend.auth.dto.*;
import com.ebook.backend.auth.entity.EmailVerificationToken;
import com.ebook.backend.auth.entity.PasswordResetToken;
import com.ebook.backend.auth.model.MembershipTier;
import com.ebook.backend.auth.repository.EmailVerificationTokenRepository;
import com.ebook.backend.auth.repository.PasswordResetTokenRepository;
import com.ebook.backend.auth.service.AuthService;
import com.ebook.backend.auth.service.EmailService;
import com.ebook.backend.auth.service.KeycloakService;
import com.ebook.backend.auth.util.JwtClaims;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.common.exception.EmailNotVerifiedException;
import com.ebook.backend.common.exception.UnauthorizedException;
import com.ebook.backend.user.dto.UserResponse;
import com.ebook.backend.user.entity.User;
import com.ebook.backend.user.exception.UserNotFoundException;
import com.ebook.backend.user.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final KeycloakService keycloakService;
    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final EmailService emailService;
    private final JwtClaims jwtClaims;

    @Value("${app.auth-links.web-base-url}")
    private String authLinksWebUrl;

    @Value("${app.auth-links.mobile-scheme}")
    private String authLinksMobileScheme;

    @Override
    public Mono<AuthSession> login(LoginRequest request) {
        return keycloakService
            .authenticate(request)
            .zipWith(
                userRepository
                    .findByEmail(request.getEmail())
                    .switchIfEmpty(
                        Mono.error(
                            new UserNotFoundException(request.getEmail())
                        )
                    )
            )
            .map(tuple -> {
                TokenResponse tokens = tuple.getT1();
                                boolean emailVerified = jwtClaims.isEmailVerified(
                    tokens.getAccessToken()
                );
                return AuthSession.builder()
                    .tokens(tokens)
                    .user(toUserResponse(tuple.getT2(), emailVerified))
                    .build();
            });
    }

    @Override
    public Mono<AuthSession> register(RegisterRequest request) {
        return keycloakService
            .registerUser(
                request.getFirstName(),
                request.getLastName(),
                request.getEmail()
            )
            .flatMap(userId -> {
                User user = User.builder()
                    .id(userId)
                    .firstName(request.getFirstName())
                    .lastName(request.getLastName())
                    .email(request.getEmail())
                    .tier(MembershipTier.FREE.name())
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .isNew(true)
                    .build();

                return userRepository
                    .save(user)
                    .delayUntil(saved ->
                        keycloakService.setPassword(
                            userId,
                            request.getPassword()
                        )
                    )
                    .flatMap(saved ->
                        keycloakService
                            .authenticate(
                                new LoginRequest(
                                    request.getEmail(),
                                    request.getPassword()
                                )
                            )
                            .map(tokens -> {
                boolean emailVerified = jwtClaims.isEmailVerified(
                                    tokens.getAccessToken()
                                );
                                return AuthSession.builder()
                                    .tokens(tokens)
                                    .user(toUserResponse(saved, emailVerified))
                                    .build();
                            })
                    );
            });
    }

    @Override
    public Mono<UserResponse> me(String userId, boolean emailVerified) {
        return userRepository
            .findById(userId)
            .switchIfEmpty(Mono.error(new UserNotFoundException(userId)))
            .map(user -> toUserResponse(user, emailVerified));
    }

    @Override
    public Mono<TokenResponse> refreshToken(RefreshTokenRequest request) {
        return keycloakService.refreshToken(request.getRefreshToken());
    }

    @Override
    public Mono<Void> logout(String refreshToken) {
        return keycloakService.logout(refreshToken);
    }

    @Override
    public Mono<ApiResponse<Void>> changePassword(
        String userId,
        ChangePasswordRequest request
    ) {
        return userRepository
            .findById(userId)
            .switchIfEmpty(Mono.error(new UserNotFoundException(userId)))
            .flatMap(user ->
                keycloakService.isEmailVerifiedByEmail(user.getEmail())
                    .flatMap(verified -> {
                        if (!verified) {
                            return Mono.error(new EmailNotVerifiedException(
                                "Email must be verified before changing password"
                            ));
                        }
                        return keycloakService
                            .authenticate(
                                new LoginRequest(user.getEmail(), request.getOldPassword())
                            )
                            .flatMap(tokens ->
                                keycloakService.setPassword(
                                        user.getId(),
                                        request.getNewPassword()
                                    )
                                    .thenReturn(ApiResponse.success(
                                        null,
                                        "Password changed successfully"
                                    ))
                            );
                    })
            );
    }

    @Override
    public Mono<ApiResponse<Void>> forgotPassword(
        String platform,
        ForgotPasswordRequest request
    ) {
        return userRepository
            .findByEmail(request.getEmail())
            .flatMap(user -> {
                String token = UUID.randomUUID().toString();
                PasswordResetToken resetToken = PasswordResetToken.builder()
                    .id(UUID.randomUUID().toString())
                    .userId(user.getId())
                    .email(user.getEmail())
                    .token(token)
                    .expiresAt(LocalDateTime.now().plusHours(1))
                    .createdAt(LocalDateTime.now())
                    .isNew(true)
                    .build();
                String resetLink = buildResetLink(platform, token);
                return passwordResetTokenRepository
                    .save(resetToken)
                    .delayUntil(saved ->
                        emailService.sendPasswordResetEmail(
                            user.getEmail(),
                            token,
                            resetLink
                        )
                    );
            })
            .thenReturn(
                ApiResponse.success(
                    null,
                    "If the email exists, a reset link has been sent."
                )
            );
    }

    private String buildResetLink(String platform, String token) {
        if ("mobile".equalsIgnoreCase(platform)) {
            return authLinksMobileScheme + "reset-password?token=" + token;
        }
        return authLinksWebUrl + "/reset-password?token=" + token;
    }

    @Override
    public Mono<ApiResponse<Void>> resetPassword(ResetPasswordRequest request) {
        return passwordResetTokenRepository
            .findByToken(request.getToken())
            .switchIfEmpty(
                Mono.error(
                    new UnauthorizedException("Invalid or expired token")
                )
            )
            .flatMap(token -> {
                if (
                    token.getUsedAt() != null ||
                    token.getExpiresAt().isBefore(LocalDateTime.now())
                ) {
                    return Mono.error(
                        new UnauthorizedException("Invalid or expired token")
                    );
                }
                return keycloakService
                    .resetPasswordByEmail(
                        token.getEmail(),
                        request.getNewPassword()
                    )
                    .then(
                        Mono.defer(() -> {
                            token.setUsedAt(LocalDateTime.now());
                            return passwordResetTokenRepository.save(token);
                        })
                    );
            })
            .thenReturn(
                ApiResponse.success(null, "Password reset successfully")
            );
    }

    @Override
    public Mono<ApiResponse<Void>> verifyEmail(VerifyEmailRequest request) {
        return emailVerificationTokenRepository
            .findByToken(request.getToken())
            .switchIfEmpty(
                Mono.error(new UnauthorizedException("Invalid or expired token"))
            )
            .flatMap(token -> {
                if (
                    token.getUsedAt() != null ||
                    token.getExpiresAt().isBefore(LocalDateTime.now())
                ) {
                    return Mono.error(
                        new UnauthorizedException("Invalid or expired token")
                    );
                }
                token.setUsedAt(LocalDateTime.now());
                return emailVerificationTokenRepository
                    .save(token)
                    .then(
                        keycloakService.markEmailVerifiedByEmail(
                            token.getEmail()
                        )
                    );
            })
            .thenReturn(ApiResponse.success(null, "Email verified successfully"));
    }

    @Override
    public Mono<ApiResponse<Void>> resendVerification(
        ResendVerificationRequest request
    ) {
        return userRepository
            .findByEmail(request.getEmail())
            .flatMap(user -> {
                String token = UUID.randomUUID().toString();
                EmailVerificationToken verificationToken =
                    EmailVerificationToken.builder()
                        .id(UUID.randomUUID().toString())
                        .userId(user.getId())
                        .email(user.getEmail())
                        .token(token)
                        .expiresAt(
                            LocalDateTime.now().plusHours(24)
                        )
                        .createdAt(LocalDateTime.now())
                        .isNew(true)
                        .build();
                String verifyLink = authLinksWebUrl + "/verify-email?token=" + token;
                return emailVerificationTokenRepository
                    .save(verificationToken)
                    .delayUntil(saved ->
                        emailService.sendVerificationEmail(
                            user.getEmail(),
                            token,
                            verifyLink
                        )
                    );
            })
            .thenReturn(
                ApiResponse.success(
                    null,
                    "If the email exists, a verification link has been sent."
                )
            );
    }

    private UserResponse toUserResponse(User user, boolean emailVerified) {
        return UserResponse.builder()
            .id(user.getId())
            .firstName(user.getFirstName())
            .lastName(user.getLastName())
            .email(user.getEmail())
            .avatarUrl(user.getAvatarUrl())
            .tier(parseTier(user.getTier()))
            .emailVerified(emailVerified)
            .build();
    }

    private MembershipTier parseTier(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return MembershipTier.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
