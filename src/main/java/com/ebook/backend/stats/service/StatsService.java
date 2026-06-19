package com.ebook.backend.stats.service;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.stats.dto.*;
import java.time.LocalDate;
import java.util.List;
import reactor.core.publisher.Mono;

public interface StatsService {
    Mono<ApiResponse<List<ReadingStatResponse>>> getReadingStats(
        String userId,
        String period
    );

    Mono<ApiResponse<ReadingStatResponse>> upsertReadingStat(
        String userId,
        UpsertReadingStatRequest request
    );

    Mono<ApiResponse<List<AchievementResponse>>> getAchievements(String userId);

    Mono<ApiResponse<List<ReadingGoalResponse>>> getActiveGoals(String userId);

    Mono<ApiResponse<ReadingGoalResponse>> createOrUpdateGoal(
        String userId,
        CreateReadingGoalRequest request
    );

    Mono<ApiResponse<ReadingGoalResponse>> updateGoal(
        String userId,
        String goalId,
        UpdateReadingGoalRequest request
    );

    Mono<ApiResponse<Void>> deleteGoal(String userId, String goalId);

    Mono<Void> incrementReadingTime(
        String userId,
        LocalDate date,
        int minutesToAdd
    );

    Mono<Integer> computeCurrentValue(
        String userId,
        String type,
        LocalDate periodStart,
        LocalDate periodEnd
    );
}
