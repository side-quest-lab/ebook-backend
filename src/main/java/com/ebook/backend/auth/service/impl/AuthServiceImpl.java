package com.ebook.backend.auth.service.impl;

import com.ebook.backend.auth.dto.AuthSession;
import com.ebook.backend.auth.dto.LoginRequest;
import com.ebook.backend.auth.dto.RefreshTokenRequest;
import com.ebook.backend.auth.dto.RegisterRequest;
import com.ebook.backend.auth.dto.TokenResponse;
import com.ebook.backend.auth.model.MembershipTier;
import com.ebook.backend.auth.service.AuthService;
import com.ebook.backend.auth.service.KeycloakService;
import com.ebook.backend.user.dto.UserResponse;
import com.ebook.backend.user.entity.User;
import com.ebook.backend.user.exception.UserNotFoundException;
import com.ebook.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final KeycloakService keycloakService;
    private final UserRepository userRepository;

    @Override
    public Mono<AuthSession> login(LoginRequest request) {
        return keycloakService.authenticate(request)
                .zipWith(userRepository.findByEmail(request.getEmail())
                        .switchIfEmpty(Mono.error(new UserNotFoundException(request.getEmail()))))
                .map(tuple -> AuthSession.builder()
                        .tokens(tuple.getT1())
                        .user(toUserResponse(tuple.getT2()))
                        .build());
    }

    @Override
    public Mono<AuthSession> register(RegisterRequest request) {
        return keycloakService.registerUser(request.getFirstName(), request.getLastName(), request.getEmail())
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

                    return userRepository.save(user)
                            .delayUntil(saved -> keycloakService.setPassword(userId, request.getPassword()))
                            .flatMap(saved -> keycloakService.authenticate(
                                            new LoginRequest(request.getEmail(), request.getPassword()))
                                    .map(tokens -> AuthSession.builder()
                                            .tokens(tokens)
                                            .user(toUserResponse(saved))
                                            .build()));
                });
    }

    @Override
    public Mono<UserResponse> me(String userId) {
        return userRepository.findById(userId)
                .switchIfEmpty(Mono.error(new UserNotFoundException(userId)))
                .map(this::toUserResponse);
    }

    @Override
    public Mono<TokenResponse> refreshToken(RefreshTokenRequest request) {
        return keycloakService.refreshToken(request.getRefreshToken());
    }

    @Override
    public Mono<Void> logout(String refreshToken) {
        return keycloakService.logout(refreshToken);
    }

    private UserResponse toUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .avatarUrl(user.getAvatarUrl())
                .tier(parseTier(user.getTier()))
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
