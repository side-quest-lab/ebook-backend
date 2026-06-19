package com.ebook.backend.auth.repository;

import com.ebook.backend.auth.entity.EmailVerificationToken;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface EmailVerificationTokenRepository extends ReactiveCrudRepository<EmailVerificationToken, String> {

    Mono<EmailVerificationToken> findByToken(String token);
}
