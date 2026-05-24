package com.ebook.backend.stats.repository;

import com.ebook.backend.stats.entity.UserAchievement;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

public interface UserAchievementRepository extends ReactiveCrudRepository<UserAchievement, String> {

    Flux<UserAchievement> findByUserId(String userId);
}
