package com.ebook.backend.auth.service;

import reactor.core.publisher.Mono;

public interface EmailService {

    Mono<Void> sendPasswordResetEmail(String email, String token, String resetLink);
}
