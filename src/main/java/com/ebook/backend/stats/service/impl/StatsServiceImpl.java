package com.ebook.backend.stats.service.impl;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.stats.dto.*;
import com.ebook.backend.stats.entity.Achievement;
import com.ebook.backend.stats.entity.ReadingGoal;
import com.ebook.backend.stats.entity.ReadingStat;
import com.ebook.backend.stats.entity.UserAchievement;
import com.ebook.backend.stats.repository.AchievementRepository;
import com.ebook.backend.stats.repository.ReadingGoalRepository;
import com.ebook.backend.stats.repository.ReadingStatRepository;
import com.ebook.backend.stats.repository.UserAchievementRepository;
import com.ebook.backend.stats.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private final ReadingStatRepository readingStatRepository;
    private final AchievementRepository achievementRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final ReadingGoalRepository readingGoalRepository;

    @Override
    public Mono<ApiResponse<List<ReadingStatResponse>>> getReadingStats(String userId, String period) {
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = switch (period != null ? period : "week") {
            case "month" -> endDate.minusMonths(1);
            case "year" -> endDate.minusYears(1);
            default -> endDate.minusWeeks(1);
        };

        return readingStatRepository.findByUserIdAndDateBetween(userId, startDate, endDate)
                .map(this::toStatResponse)
                .collectList()
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<ReadingStatResponse>> upsertReadingStat(String userId, UpsertReadingStatRequest request) {
        return readingStatRepository.findByUserIdAndDate(userId, request.getDate())
                .flatMap(existing -> {
                    if (request.getPagesRead() != null) existing.setPagesRead(request.getPagesRead());
                    if (request.getReadingTimeMinutes() != null) existing.setReadingTimeMinutes(request.getReadingTimeMinutes());
                    if (request.getBooksCompleted() != null) existing.setBooksCompleted(request.getBooksCompleted());
                    existing.setUpdatedAt(LocalDateTime.now());
                    return readingStatRepository.save(existing);
                })
                .switchIfEmpty(Mono.defer(() -> {
                    ReadingStat stat = ReadingStat.builder()
                            .id(UUID.randomUUID().toString())
                            .userId(userId)
                            .date(request.getDate())
                            .pagesRead(request.getPagesRead() != null ? request.getPagesRead() : 0)
                            .readingTimeMinutes(request.getReadingTimeMinutes() != null ? request.getReadingTimeMinutes() : 0)
                            .booksCompleted(request.getBooksCompleted() != null ? request.getBooksCompleted() : 0)
                            .createdAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .isNew(true)
                            .build();
                    return readingStatRepository.save(stat);
                }))
                .map(this::toStatResponse)
                .map(ApiResponse::success);
    }

    @Override
    public Mono<Void> incrementReadingTime(String userId, LocalDate date, int minutesToAdd) {
        return readingStatRepository.findByUserIdAndDate(userId, date)
                .flatMap(existing -> {
                    int current = existing.getReadingTimeMinutes() != null ? existing.getReadingTimeMinutes() : 0;
                    existing.setReadingTimeMinutes(current + minutesToAdd);
                    existing.setUpdatedAt(LocalDateTime.now());
                    return readingStatRepository.save(existing);
                })
                .switchIfEmpty(Mono.defer(() -> {
                    ReadingStat stat = ReadingStat.builder()
                            .id(UUID.randomUUID().toString())
                            .userId(userId)
                            .date(date)
                            .pagesRead(0)
                            .readingTimeMinutes(minutesToAdd)
                            .booksCompleted(0)
                            .createdAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .isNew(true)
                            .build();
                    return readingStatRepository.save(stat);
                }))
                .then();
    }

    @Override
    public Mono<ApiResponse<List<AchievementResponse>>> getAchievements(String userId) {
        Mono<List<UserAchievement>> userAchievementsMono = userAchievementRepository.findByUserId(userId)
                .collectList();

        Mono<List<Achievement>> allAchievementsMono = achievementRepository.findAll()
                .collectList();

        return Mono.zip(userAchievementsMono, allAchievementsMono)
                .map(tuple -> {
                    Set<String> unlockedIds = tuple.getT1().stream()
                            .map(UserAchievement::getAchievementId)
                            .collect(Collectors.toSet());
                    Map<String, LocalDateTime> unlockedAtMap = tuple.getT1().stream()
                            .collect(Collectors.toMap(UserAchievement::getAchievementId, UserAchievement::getUnlockedAt));

                    List<AchievementResponse> responses = tuple.getT2().stream()
                            .map(achievement -> AchievementResponse.builder()
                                    .id(achievement.getId())
                                    .name(achievement.getName())
                                    .description(achievement.getDescription())
                                    .iconUrl(achievement.getIconUrl())
                                    .category(achievement.getCategory())
                                    .threshold(achievement.getThreshold())
                                    .unlocked(unlockedIds.contains(achievement.getId()))
                                    .unlockedAt(unlockedAtMap.get(achievement.getId()))
                                    .build())
                            .toList();
                    return ApiResponse.success(responses);
                });
    }

    @Override
    public Mono<ApiResponse<List<ReadingGoalResponse>>> getActiveGoals(String userId) {
        return readingGoalRepository.findByUserIdAndIsActiveTrue(userId)
                .map(this::toGoalResponse)
                .collectList()
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<ReadingGoalResponse>> createOrUpdateGoal(String userId, CreateReadingGoalRequest request) {
        ReadingGoal goal = ReadingGoal.builder()
                .id(UUID.randomUUID().toString())
                .userId(userId)
                .type(request.getType())
                .targetValue(request.getTargetValue())
                .currentValue(0)
                .periodStart(request.getPeriodStart())
                .periodEnd(request.getPeriodEnd())
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .isNew(true)
                .build();
        return readingGoalRepository.save(goal)
                .map(this::toGoalResponse)
                .map(ApiResponse::success);
    }

    private ReadingStatResponse toStatResponse(ReadingStat stat) {
        return ReadingStatResponse.builder()
                .id(stat.getId())
                .date(stat.getDate())
                .pagesRead(stat.getPagesRead())
                .readingTimeMinutes(stat.getReadingTimeMinutes())
                .booksCompleted(stat.getBooksCompleted())
                .build();
    }

    private ReadingGoalResponse toGoalResponse(ReadingGoal goal) {
        return ReadingGoalResponse.builder()
                .id(goal.getId())
                .type(goal.getType())
                .targetValue(goal.getTargetValue())
                .currentValue(goal.getCurrentValue())
                .periodStart(goal.getPeriodStart())
                .periodEnd(goal.getPeriodEnd())
                .isActive(goal.getIsActive())
                .build();
    }
}
