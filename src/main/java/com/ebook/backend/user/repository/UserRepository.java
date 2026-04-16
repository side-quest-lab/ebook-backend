package com.ebook.backend.user.repository;

import com.ebook.backend.user.entity.User;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
public interface UserRepository extends R2dbcRepository<User, String> {
    Mono<User> findByKeycloakId(String keycloakId);
    Mono<User> findByEmail(String email);
}
