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

    private static final String PASSWORD_RESET_TEMPLATE = "templates/password-reset-email.html";
    private static final String VERIFICATION_TEMPLATE = "templates/verify-email.html";
    private static final String LINK_PLACEHOLDER = "{{resetLink}}";
    private static final String VERIFY_LINK_PLACEHOLDER = "{{verifyLink}}";
    private static final String PASSWORD_RESET_SUBJECT = "Reset your password";
    private static final String VERIFICATION_SUBJECT = "Verify your email";

    private final Resend resend;
    private final String passwordResetTemplate;
    private final String verificationTemplate;

    @Value("${app.email.from}")
    private String fromAddress;

    public EmailServiceImpl(@Value("${app.email.resend-api-key}") String apiKey) {
        this.resend = new Resend(apiKey);
        this.passwordResetTemplate = loadTemplate(PASSWORD_RESET_TEMPLATE);
        this.verificationTemplate = loadTemplate(VERIFICATION_TEMPLATE);
    }

    @Override
    public Mono<Void> sendPasswordResetEmail(String email, String token, String resetLink) {
        String html = passwordResetTemplate.replace(LINK_PLACEHOLDER, resetLink);
        return send(email, PASSWORD_RESET_SUBJECT, html)
                .doOnSuccess(_ -> log.info("Password reset email sent to {}", email));
    }

    @Override
    public Mono<Void> sendVerificationEmail(String email, String token, String verifyLink) {
        String html = verificationTemplate.replace(VERIFY_LINK_PLACEHOLDER, verifyLink);
        return send(email, VERIFICATION_SUBJECT, html)
                .doOnSuccess(_ -> log.info("Verification email sent to {}", email));
    }

    private Mono<Void> send(String to, String subject, String html) {
        return Mono.fromCallable(() -> {
            try {
                CreateEmailOptions params = CreateEmailOptions.builder()
                        .from(fromAddress)
                        .to(to)
                        .subject(subject)
                        .html(html)
                        .build();
                resend.emails().send(params);
                return null;
            } catch (ResendException e) {
                log.error("Failed to send email to {} (subject={}): {}", to, subject, e.getMessage());
                throw new RuntimeException("Failed to send email", e);
            }
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    private String loadTemplate(String path) {
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load email template: " + path, e);
        }
    }
}
