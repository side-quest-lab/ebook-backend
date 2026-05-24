package com.ebook.backend.stats.repository;

import com.ebook.backend.stats.entity.ReadingGoal;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

public interface ReadingGoalRepository extends ReactiveCrudRepository<ReadingGoal, String> {

    Flux<ReadingGoal> findByUserIdAndIsActiveTrue(String userId);
}
