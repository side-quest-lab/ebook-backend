package com.ebook.backend.auth.service.impl;

import com.ebook.backend.auth.service.EmailService;
import com.resend.Resend;
import com.resend.core.exception.ResendException;
import com.resend.services.emails.model.CreateEmailOptions;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Slf4j
@Service
public class EmailServiceImpl implements EmailService {

    private static final String TEMPLATE_PATH = "templates/password-reset-email.html";
    private static final String LINK_PLACEHOLDER = "{{resetLink}}";
    private static final String SUBJECT = "Reset your password";

    private final Resend resend;
    private final String template;

    @Value("${app.email.from}")
    private String fromAddress;

    public EmailServiceImpl(@Value("${app.email.resend-api-key}") String apiKey) {
        this.resend = new Resend(apiKey);
        this.template = loadTemplate();
    }

    @Override
    public Mono<Void> sendPasswordResetEmail(String email, String token, String resetLink) {
        String html = template.replace(LINK_PLACEHOLDER, resetLink);

        return Mono.fromCallable(() -> {
            try {
                CreateEmailOptions params = CreateEmailOptions.builder()
                        .from(fromAddress)
                        .to(email)
                        .subject(SUBJECT)
                        .html(html)
                        .build();
                resend.emails().send(params);
                log.info("Password reset email sent to {}", email);
                return null;
            } catch (ResendException e) {
                log.error("Failed to send password reset email to {}: {}", email, e.getMessage());
                throw new RuntimeException("Failed to send password reset email", e);
            }
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    private String loadTemplate() {
        try (var input = new ClassPathResource(TEMPLATE_PATH).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load email template: " + TEMPLATE_PATH, e);
        }
    }
}
