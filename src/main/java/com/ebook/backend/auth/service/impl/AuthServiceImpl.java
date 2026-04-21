package com.ebook.backend.auth.service.impl;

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
    public Mono<TokenResponse> login(LoginRequest request) {
        return keycloakService.authenticate(request);
    }

    @Override
    public Mono<UserResponse> register(RegisterRequest request) {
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

                    return userRepository.save(user).map(u -> UserResponse.builder()
                                .id(u.getId())
                                .firstName(u.getFirstName())
                                .lastName(u.getLastName())
                                .email(u.getEmail())
                                .avatarUrl(u.getAvatarUrl())
                                .tier(u.getTier() == null ? null : MembershipTier.valueOf(user.getTier()))
                                .build()
                            ).delayUntil(_ -> keycloakService.setPassword(userId, request.getPassword()));
                });
    }

    @Override
    public Mono<UserResponse> me(String userId) {
        return userRepository.findById(userId)
                .switchIfEmpty(Mono.error(new UserNotFoundException(userId)))
                .map(user -> UserResponse.builder()
                        .id(user.getId())
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .email(user.getEmail())
                        .avatarUrl(user.getAvatarUrl())
                        .tier(user.getTier() == null ? null : MembershipTier.valueOf(user.getTier()))
                        .build()
                );
    }

    @Override
    public Mono<TokenResponse> refreshToken(RefreshTokenRequest request) {
        return keycloakService.refreshToken(request.getRefreshToken());
    }

    @Override
    public Mono<Void> logout(String refreshToken) {
        return keycloakService.logout(refreshToken);
    }
}
