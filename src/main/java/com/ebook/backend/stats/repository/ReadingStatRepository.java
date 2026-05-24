package com.ebook.backend.stats.repository;

import com.ebook.backend.stats.entity.ReadingStat;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDate;

public interface ReadingStatRepository extends ReactiveCrudRepository<ReadingStat, String> {

    Mono<ReadingStat> findByUserIdAndDate(String userId, LocalDate date);

    @Query("SELECT * FROM reading_stats WHERE user_id = :userId AND date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    Flux<ReadingStat> findByUserIdAndDateBetween(String userId, LocalDate startDate, LocalDate endDate);
}
