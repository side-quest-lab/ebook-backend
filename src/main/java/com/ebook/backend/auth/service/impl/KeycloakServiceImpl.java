package com.ebook.backend.auth.service.impl;

import com.ebook.backend.auth.dto.LoginRequest;
import com.ebook.backend.auth.dto.TokenResponse;
import com.ebook.backend.auth.exception.InvalidCredentialsException;
import com.ebook.backend.auth.exception.UserAlreadyExistsException;
import com.ebook.backend.auth.service.KeycloakService;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Slf4j
@Service
@RequiredArgsConstructor
public class KeycloakServiceImpl implements KeycloakService {

    @Value("${keycloak.realm}")
    private String realm;

    @Value("${keycloak.resource}")
    private String clientId;

    @Value("${keycloak.credentials.secret}")
    private String clientSecret;

    private final Keycloak keycloak;

    private final WebClient webClient;

    @Override
    public Mono<TokenResponse> authenticate(LoginRequest request) {
        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("client_id", clientId);
        formData.add("client_secret", clientSecret);
        formData.add("username", request.getEmail());
        formData.add("password", request.getPassword());
        formData.add("grant_type", OAuth2Constants.PASSWORD);

        return webClient.post()
                .uri("/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .bodyValue(formData)
                .retrieve()
                .onStatus(
                        HttpStatusCode::isError,
                        _ -> Mono.error(
                                new InvalidCredentialsException("Invalid email or password")
                        )
                )
                .bodyToMono(TokenResponse.class);
    }

    @Override
    public Mono<String> registerUser(String firstName, String lastName, String email) {
        return Mono.fromCallable(() -> {

            var usersResource = keycloak.realm(realm).users();

            var existing = usersResource.searchByEmail(email, true);
            if (!existing.isEmpty()) {
                throw new UserAlreadyExistsException(email);
            }

            UserRepresentation user = new UserRepresentation();
            user.setEnabled(true);
            user.setEmail(email);
            user.setUsername(email);
            user.setFirstName(firstName);
            user.setLastName(lastName);
            user.setEmailVerified(false);

            Response response = usersResource.create(user);

            if (response.getStatus() != 201) {
                throw new RuntimeException("Failed to create user in Keycloak");
            }

            return extractId(response);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Void> setPassword(String userId, String password) {
        return Mono.fromCallable(() -> {
            CredentialRepresentation cred = new CredentialRepresentation();
            cred.setType(CredentialRepresentation.PASSWORD);
            cred.setValue(password);
            cred.setTemporary(false);

            keycloak.realm(realm).users().get(userId).resetPassword(cred);
            return null;
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Void> resetPasswordByEmail(String email, String newPassword) {
        return Mono.fromCallable(() -> {
            var users = keycloak.realm(realm).users().searchByEmail(email, true);
            if (users.isEmpty()) {
                throw new RuntimeException("User not found in Keycloak");
            }
            String userId = users.get(0).getId();
            CredentialRepresentation cred = new CredentialRepresentation();
            cred.setType(CredentialRepresentation.PASSWORD);
            cred.setValue(newPassword);
            cred.setTemporary(false);
            keycloak.realm(realm).users().get(userId).resetPassword(cred);
            return null;
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Void> markEmailVerifiedByEmail(String email) {
        return Mono.fromCallable(() -> {
            var users = keycloak.realm(realm).users().searchByEmail(email, true);
            if (users.isEmpty()) {
                throw new RuntimeException("User not found in Keycloak");
            }
            UserRepresentation user = users.get(0);
            user.setEmailVerified(true);
            keycloak.realm(realm).users().get(user.getId()).update(user);
            return null;
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Boolean> isEmailVerifiedByEmail(String email) {
        return Mono.fromCallable(() -> {
            var users = keycloak.realm(realm).users().searchByEmail(email, true);
            if (users.isEmpty()) {
                return false;
            }
            return Boolean.TRUE.equals(users.get(0).isEmailVerified());
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<TokenResponse> refreshToken(String refreshToken) {
        return webClient.post()
                .uri("/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters
                        .fromFormData("client_id", clientId)
                        .with("client_secret", clientSecret)
                        .with("grant_type", OAuth2Constants.REFRESH_TOKEN)
                        .with("refresh_token", refreshToken)
                )
                .retrieve()
                .onStatus(
                        HttpStatusCode::isError,
                        _ -> Mono.error(
                                new RuntimeException("Failed to refresh token")
                        )
                )
                .bodyToMono(TokenResponse.class);
    }

    @Override
    public Mono<Void> logout(String refreshToken) {
        return webClient.post()
                .uri("/logout")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters
                        .fromFormData("client_id", clientId)
                        .with("client_secret", clientSecret)
                        .with("refresh_token", refreshToken))
                .retrieve()
                .onStatus(
                        HttpStatusCode::isError,
                        _ -> Mono.error(
                                new RuntimeException("Failed to logout")
                        )
                )
                .toBodilessEntity()
                .then();
    }

    private String extractId(Response response) {
        return response.getLocation().getPath().replaceAll(".*/([^/]+)$", "$1");
    }
}
