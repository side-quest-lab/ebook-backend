package com.ebook.backend.auth.service;

import com.ebook.backend.auth.dto.*;
import com.ebook.backend.auth.model.MembershipTier;
import com.ebook.backend.user.dto.UserResponse;
import com.ebook.backend.user.entity.User;
import com.ebook.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final KeycloakService keycloakService;
    private final UserRepository userRepository;

    public Mono<AuthResponse> login(LoginRequest request) {
        return keycloakService.authenticate(request)
            .flatMap(tokenResponse ->
                extractKeycloakIdFromToken(tokenResponse.getAccessToken())
                    .flatMap(keycloakId ->
                        getOrCreateUser(keycloakId, request.getEmail(), null)
                            .map(user -> AuthResponse.builder()
                                .accessToken(tokenResponse.getAccessToken())
                                .refreshToken(tokenResponse.getRefreshToken())
                                .expiresIn(tokenResponse.getExpiresIn())
                                .user(UserResponse.builder()
                                    .id(user.getId())
                                    .name(user.getName())
                                    .email(user.getEmail())
                                    .avatarUrl(user.getAvatarUrl())
                                    .tier(user.getTier())
                                    .build())
                                .build())
                    )
            );
    }

    public Mono<AuthResponse> register(RegisterRequest request) {
        return keycloakService.registerUser(request.getName(), request.getEmail())
            .flatMap(keycloakId ->
                keycloakService.setPassword(keycloakId, request.getPassword())
                    .thenReturn(keycloakId)
            )
            .flatMap(keycloakId -> {
                User user = new User();
                user.setId(UUID.randomUUID().toString());
                user.setKeycloakId(keycloakId);
                user.setName(request.getName());
                user.setEmail(request.getEmail());
                user.setTier(MembershipTier.FREE);
                user.setJoinDate(LocalDateTime.now());
                user.setCreatedAt(LocalDateTime.now());
                user.setUpdatedAt(LocalDateTime.now());

                return userRepository.save(user);
            })
            .flatMap(user -> {
                LoginRequest loginRequest = new LoginRequest();
                loginRequest.setEmail(request.getEmail());
                loginRequest.setPassword(request.getPassword());

                return keycloakService.authenticate(loginRequest)
                    .map(tokenResponse -> AuthResponse.builder()
                        .accessToken(tokenResponse.getAccessToken())
                        .refreshToken(tokenResponse.getRefreshToken())
                        .expiresIn(tokenResponse.getExpiresIn())
                        .user(UserResponse.builder()
                            .id(user.getId())
                            .name(user.getName())
                            .email(user.getEmail())
                            .tier(user.getTier())
                            .build())
                        .build());
            });
    }

    public Mono<AuthResponse> refreshToken(RefreshTokenRequest request) {
        return keycloakService.refreshToken(request.getRefreshToken())
            .flatMap(tokenResponse ->
                extractKeycloakIdFromToken(tokenResponse.getAccessToken())
                    .flatMap(keycloakId ->
                        userRepository.findByKeycloakId(keycloakId)
                            .map(user -> AuthResponse.builder()
                                .accessToken(tokenResponse.getAccessToken())
                                .refreshToken(tokenResponse.getRefreshToken())
                                .expiresIn(tokenResponse.getExpiresIn())
                                .user(UserResponse.builder()
                                    .id(user.getId())
                                    .name(user.getName())
                                    .email(user.getEmail())
                                    .avatarUrl(user.getAvatarUrl())
                                    .tier(user.getTier())
                                    .build())
                                .build())
                    )
            );
    }

    public Mono<Void> logout(String refreshToken) {
        return keycloakService.logout(refreshToken);
    }

    private Mono<User> getOrCreateUser(String keycloakId, String email, String name) {
        return userRepository.findByKeycloakId(keycloakId)
            .switchIfEmpty(
                email != null
                    ? userRepository.findByEmail(email)
                        .switchIfEmpty(
                            Mono.defer(() -> {
                                User user = new User();
                                user.setId(UUID.randomUUID().toString());
                                user.setKeycloakId(keycloakId);
                                user.setEmail(email);
                                user.setName(name != null ? name : email);
                                user.setTier(MembershipTier.FREE);
                                user.setJoinDate(LocalDateTime.now());
                                user.setCreatedAt(LocalDateTime.now());
                                user.setUpdatedAt(LocalDateTime.now());
                                return userRepository.save(user);
                            })
                        )
                    : Mono.error(new RuntimeException("User not found"))
            );
    }

    private Mono<String> extractKeycloakIdFromToken(String token) {
        return Mono.fromCallable(() -> {
            String[] parts = token.split("\\.");
            if (parts.length < 2) {
                throw new RuntimeException("Invalid token format");
            }
            String payload = new String(
                java.util.Base64.getUrlDecoder().decode(parts[1]),
                StandardCharsets.UTF_8
            );

            int subIndex = payload.indexOf("\"sub\":");
            if (subIndex == -1) {
                throw new RuntimeException("sub claim not found");
            }
            int start = payload.indexOf("\"", subIndex + 6) + 1;
            int end = payload.indexOf("\"", start);
            return payload.substring(start, end);
        });
    }
}
