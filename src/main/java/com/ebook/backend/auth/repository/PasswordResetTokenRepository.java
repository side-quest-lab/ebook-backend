package com.ebook.backend.auth.repository;

import com.ebook.backend.auth.entity.PasswordResetToken;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface PasswordResetTokenRepository extends ReactiveCrudRepository<PasswordResetToken, String> {

    Mono<PasswordResetToken> findByToken(String token);
}
