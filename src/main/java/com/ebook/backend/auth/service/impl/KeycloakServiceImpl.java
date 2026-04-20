package com.ebook.backend.auth.service.impl;

import com.ebook.backend.auth.dto.LoginRequest;
import com.ebook.backend.auth.dto.LoginResponse;
import com.ebook.backend.auth.exception.InvalidCredentialsException;
import com.ebook.backend.auth.exception.UserAlreadyExistsException;
import com.ebook.backend.auth.service.KeycloakService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Slf4j
@Service
@RequiredArgsConstructor
public class KeycloakServiceImpl implements KeycloakService {
    @Value("${keycloak.auth-server-url}")
    private String authServerUrl;

    @Value("${keycloak.realm}")
    private String realm;

    @Value("${keycloak.resource}")
    private String clientId;

    @Value("${keycloak.credentials.secret}")
    private String clientSecret;

    private final Keycloak keycloak;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final OkHttpClient httpClient = new OkHttpClient();

    @Override
    public Mono<LoginResponse> authenticate(LoginRequest request) {
        return Mono.fromCallable(() -> {

            RequestBody formBody = new FormBody.Builder()
                    .add("client_id", clientId)
                    .add("client_secret", clientSecret)
                    .add("grant_type", OAuth2Constants.PASSWORD)
                    .add("username", request.getEmail())
                    .add("password", request.getPassword())
                    .build();

            Request httpRequest = new Request.Builder()
                    .url(tokenUrl())
                    .post(formBody)
                    .build();

            okhttp3.Response response = httpClient.newCall(httpRequest).execute();

            if (!response.isSuccessful()) {
                throw new InvalidCredentialsException("Invalid email or password");
            }

            assert response.body() != null;
            JsonNode json = objectMapper.readTree(response.body().string());

            return new LoginResponse(
                    json.get("access_token").asText(),
                    json.get("refresh_token").asText(),
                    json.get("expires_in").asInt()
            );
        });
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
            user.setEmailVerified(true);

            Response response = usersResource.create(user);

            if (response.getStatus() != 201) {
                throw new RuntimeException("Failed to create user in Keycloak");
            }

            return extractId(response);
        });
    }

    @Override
    public Mono<Void> setPassword(String userId, String password) {
        return Mono.fromRunnable(() -> {

            CredentialRepresentation cred = new CredentialRepresentation();
            cred.setType(CredentialRepresentation.PASSWORD);
            cred.setValue(password);
            cred.setTemporary(false);

            keycloak.realm(realm).users().get(userId).resetPassword(cred);
        });
    }

    @Override
    public Mono<LoginResponse> refreshToken(String refreshToken) {
        return Mono.fromCallable(() -> {

            RequestBody body = new FormBody.Builder()
                    .add("client_id", clientId)
                    .add("client_secret", clientSecret)
                    .add("grant_type", OAuth2Constants.REFRESH_TOKEN)
                    .add("refresh_token", refreshToken)
                    .build();

            Request request = new Request.Builder()
                    .url(tokenUrl())
                    .post(body)
                    .build();

            okhttp3.Response response = httpClient.newCall(request).execute();

            if (!response.isSuccessful()) {
                throw new RuntimeException("Failed to refresh token");
            }

            assert response.body() != null;
            JsonNode json = objectMapper.readTree(response.body().string());

            return new LoginResponse(
                    json.get("access_token").asText(),
                    json.get("refresh_token").asText(),
                    json.get("expires_in").asInt()
            );
        });
    }

    @Override
    public Mono<Void> logout(String refreshToken) {
        return Mono.fromCallable(() -> {

            RequestBody body = new FormBody.Builder()
                    .add("client_id", clientId)
                    .add("client_secret", clientSecret)
                    .add("refresh_token", refreshToken)
                    .build();

            Request request = new Request.Builder()
                    .url(logoutUrl())
                    .post(body)
                    .build();

            httpClient.newCall(request).execute();
            return null;
        });
    }

    private String tokenUrl() {
        return authServerUrl + "/realms/" + realm + "/protocol/openid-connect/token";
    }

    private String logoutUrl() {
        return authServerUrl + "/realms/" + realm + "/protocol/openid-connect/logout";
    }

    private String extractId(Response response) {
        return response.getLocation().getPath().replaceAll(".*/([^/]+)$", "$1");
    }
}
