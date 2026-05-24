package com.ebook.backend.review.repository;

import com.ebook.backend.review.entity.Review;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ReviewRepository extends ReactiveCrudRepository<Review, String> {

    @Query("SELECT * FROM reviews WHERE book_id = :bookId ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    Flux<Review> findByBookIdOrderByCreatedAtDesc(String bookId, int limit, int offset);

    Mono<Long> countByBookId(String bookId);

    Mono<Boolean> existsByBookIdAndUserId(String bookId, String userId);
}
