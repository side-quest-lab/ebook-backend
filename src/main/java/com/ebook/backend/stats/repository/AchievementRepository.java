package com.ebook.backend.stats.repository;

import com.ebook.backend.stats.entity.Achievement;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface AchievementRepository extends ReactiveCrudRepository<Achievement, String> {
}
