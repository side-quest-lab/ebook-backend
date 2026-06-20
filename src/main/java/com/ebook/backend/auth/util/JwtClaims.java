package com.ebook.backend.auth.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;

@Component
public class JwtClaims {

    private final ObjectMapper mapper;

    public JwtClaims(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> decode(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return Collections.emptyMap();
        }
        String[] parts = accessToken.split("\\.");
        if (parts.length < 2) {
            return Collections.emptyMap();
        }
        try {
            byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
            return mapper.readValue(new String(payload, StandardCharsets.UTF_8), Map.class);
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    public boolean isEmailVerified(String accessToken) {
        Object value = decode(accessToken).get("email_verified");
        if (value instanceof Boolean b) {
            return b;
        }
        return false;
    }
}
