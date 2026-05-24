package com.ebook.backend.borrow.repository;

import com.ebook.backend.borrow.entity.Borrow;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface BorrowRepository extends ReactiveCrudRepository<Borrow, String> {

    Flux<Borrow> findByUserIdAndStatus(String userId, String status);

    @Query("SELECT * FROM borrows WHERE user_id = :userId AND status = :status ORDER BY borrowed_at DESC LIMIT :limit OFFSET :offset")
    Flux<Borrow> findByUserIdAndStatusPaginated(String userId, String status, int limit, int offset);

    @Query("SELECT * FROM borrows WHERE user_id = :userId ORDER BY borrowed_at DESC LIMIT :limit OFFSET :offset")
    Flux<Borrow> findByUserIdPaginated(String userId, int limit, int offset);

    Mono<Long> countByUserIdAndStatus(String userId, String status);

    Mono<Long> countByUserId(String userId);

    Mono<Long> countByUserIdAndFormatTypeAndStatus(String userId, String formatType, String status);
}
