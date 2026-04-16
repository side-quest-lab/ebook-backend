package com.ebook.backend.auth.service;

import com.ebook.backend.auth.dto.LoginRequest;
import com.ebook.backend.auth.dto.TokenResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import jakarta.ws.rs.core.Response;
import java.util.Collections;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class KeycloakService {

    private final Keycloak keycloak;

    @Value("${keycloak.realm}")
    private String realm;

    @Value("${keycloak.public-client.id}")
    private String publicClientId;

    @Value("${keycloak.auth-server-url}")
    private String authServerUrl;

    public Mono<TokenResponse> authenticate(LoginRequest request) {
        return Mono.fromCallable(() -> {
            var keycloakClient = KeycloakBuilder.builder()
                .serverUrl(authServerUrl)
                .realm(realm)
                .grantType(OAuth2Constants.PASSWORD)
                .clientId(publicClientId)
                .username(request.getEmail())
                .password(request.getPassword())
                .build();

            var accessToken = keycloakClient.tokenManager().getAccessToken();
            var refreshToken = keycloakClient.tokenManager().refreshToken();

            return TokenResponse.builder()
                .accessToken(accessToken.getToken())
                .refreshToken(refreshToken.getToken())
                .expiresIn((int) accessToken.getExpiresIn())
                .build();
        });
    }

    public Mono<String> registerUser(String name, String email) {
        return Mono.fromCallable(() -> {
            RealmResource realmResource = keycloak.realm(realm);
            UsersResource usersResource = realmResource.users();

            var existingUsers = usersResource.searchByEmail(email, true);
            if (!existingUsers.isEmpty()) {
                throw new RuntimeException("User already exists");
            }

            UserRepresentation user = new UserRepresentation();
            user.setEnabled(true);
            user.setEmail(email);
            user.setUsername(email);
            user.setFirstName(name);
            user.setAttributes(Map.of("origin", Collections.singletonList("mobile-app")));

            Response response = usersResource.create(user);
            return extractIdFromResponse(response);
        });
    }

    public Mono<String> setPassword(String userId, String password) {
        return Mono.fromCallable(() -> {
            RealmResource realmResource = keycloak.realm(realm);
            UsersResource usersResource = realmResource.users();

            CredentialRepresentation credential = new CredentialRepresentation();
            credential.setType(CredentialRepresentation.PASSWORD);
            credential.setValue(password);
            credential.setTemporary(false);

            usersResource.get(userId).resetPassword(credential);
            return userId;
        });
    }

    public Mono<TokenResponse> refreshToken(String refreshToken) {
        return Mono.fromCallable(() -> {
            var keycloakClient = KeycloakBuilder.builder()
                .serverUrl(authServerUrl)
                .realm(realm)
                .grantType(OAuth2Constants.REFRESH_TOKEN)
                .clientId(publicClientId)
                .build();

            var accessToken = keycloakClient.tokenManager().getAccessToken();
            var newRefreshToken = keycloakClient.tokenManager().refreshToken();

            return TokenResponse.builder()
                .accessToken(accessToken.getToken())
                .refreshToken(newRefreshToken.getToken())
                .expiresIn((int) accessToken.getExpiresIn())
                .build();
        });
    }

    public Mono<Void> logout(String refreshToken) {
        return Mono.fromRunnable(() -> {
            var keycloakClient = KeycloakBuilder.builder()
                .serverUrl(authServerUrl)
                .realm(realm)
                .grantType(OAuth2Constants.REFRESH_TOKEN)
                .clientId(publicClientId)
                .build();

            keycloakClient.tokenManager().logout();
        }).then();
    }

    private String extractIdFromResponse(Response response) {
        return response.getLocation().getPath().replaceAll(".*/([^/]+)$", "$1");
    }
}
