package com.ebook.backend.user.repository;

import com.ebook.backend.user.entity.ReadingProgress;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ReadingProgressRepository extends ReactiveCrudRepository<ReadingProgress, String> {

    Mono<ReadingProgress> findByUserIdAndBookId(String userId, String bookId);

    Flux<ReadingProgress> findByUserIdOrderByLastReadAtDesc(String userId);

    @Query("SELECT rp.* FROM reading_progress rp " +
            "INNER JOIN books b ON rp.book_id = b.id " +
            "WHERE rp.user_id = :userId " +
            "AND (rp.status IS NULL OR rp.status NOT IN ('finished', 'abandoned')) " +
            "ORDER BY rp.last_read_at DESC LIMIT :limit OFFSET :offset")
    Flux<ReadingProgress> findByUserIdPaginated(String userId, int limit, int offset);

    @Query("SELECT COUNT(*) FROM reading_progress rp " +
            "WHERE rp.user_id = :userId " +
            "AND (rp.status IS NULL OR rp.status NOT IN ('finished', 'abandoned'))")
    Mono<Long> countByUserId(String userId);
}
