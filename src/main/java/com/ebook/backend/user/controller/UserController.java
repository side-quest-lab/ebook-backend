package com.ebook.backend.user.controller;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.stats.dto.*;
import com.ebook.backend.stats.service.StatsService;
import com.ebook.backend.user.dto.*;
import com.ebook.backend.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Users", description = "User profile and library APIs")
public class UserController {

    private final UserService userService;
    private final StatsService statsService;

    @GetMapping("/profile")
    @Operation(summary = "Get current user profile with stats")
    public Mono<ApiResponse<UserProfileResponse>> getProfile(@AuthenticationPrincipal Jwt jwt) {
        return userService.getProfile(jwt.getSubject());
    }

    @PatchMapping("/profile")
    @Operation(summary = "Update current user profile")
    public Mono<ApiResponse<UserProfileResponse>> updateProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(jwt.getSubject(), request);
    }

    @GetMapping("/library")
    @Operation(summary = "Get user's library, optionally filtered by shelf type")
    public Mono<ApiResponse<List<UserLibraryItemResponse>>> getLibrary(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String shelfType,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {
        return userService.getLibrary(jwt.getSubject(), shelfType, offset, limit);
    }

    @PostMapping("/library/{bookId}")
    @Operation(summary = "Add a book to user's library")
    public Mono<ApiResponse<UserLibraryItemResponse>> addToLibrary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String bookId,
            @Valid @RequestBody AddToLibraryRequest request) {
        return userService.addToLibrary(jwt.getSubject(), bookId, request.getShelfType());
    }

    @DeleteMapping("/library/{bookId}")
    @Operation(summary = "Remove a book from user's library")
    public Mono<ApiResponse<Void>> removeFromLibrary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String bookId,
            @RequestParam(required = false) String shelfType) {
        return userService.removeFromLibrary(jwt.getSubject(), bookId, shelfType);
    }

    @PutMapping("/library/{bookId}")
    @Operation(summary = "Replace the full shelf set for a book in one call")
    public Mono<ApiResponse<List<UserLibraryItemResponse>>> setLibraryShelves(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String bookId,
            @Valid @RequestBody SetShelvesRequest request) {
        return userService.setLibraryShelves(jwt.getSubject(), bookId, request);
    }

    @GetMapping("/continue-reading")
    @Operation(summary = "Get books with reading progress for continue reading")
    public Mono<ApiResponse<List<ContinueReadingResponse>>> getContinueReading(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {
        return userService.getContinueReading(jwt.getSubject(), offset, limit);
    }

    @PostMapping("/reading-progress")
    @Operation(summary = "Upsert reading progress for a book")
    public Mono<ApiResponse<Void>> upsertReadingProgress(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpsertReadingProgressRequest request) {
        return userService.upsertReadingProgress(jwt.getSubject(), request);
    }

    @GetMapping("/stats")
    @Operation(summary = "Get reading stats for a time period")
    public Mono<ApiResponse<List<ReadingStatResponse>>> getReadingStats(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "week") String period) {
        return statsService.getReadingStats(jwt.getSubject(), period);
    }

    @PostMapping("/stats")
    @Operation(summary = "Upsert daily reading stat")
    public Mono<ApiResponse<ReadingStatResponse>> upsertReadingStat(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpsertReadingStatRequest request) {
        return statsService.upsertReadingStat(jwt.getSubject(), request);
    }

    @GetMapping("/achievements")
    @Operation(summary = "Get all achievements with user unlock status")
    public Mono<ApiResponse<List<AchievementResponse>>> getAchievements(@AuthenticationPrincipal Jwt jwt) {
        return statsService.getAchievements(jwt.getSubject());
    }

    @GetMapping("/goals")
    @Operation(summary = "Get active reading goals")
    public Mono<ApiResponse<List<ReadingGoalResponse>>> getActiveGoals(@AuthenticationPrincipal Jwt jwt) {
        return statsService.getActiveGoals(jwt.getSubject());
    }

    @PostMapping("/goals")
    @Operation(summary = "Create or upsert a reading goal")
    public Mono<ApiResponse<ReadingGoalResponse>> createGoal(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateReadingGoalRequest request) {
        return statsService.createOrUpdateGoal(jwt.getSubject(), request);
    }

    @PatchMapping("/goals/{id}")
    @Operation(summary = "Patch a reading goal")
    public Mono<ApiResponse<ReadingGoalResponse>> updateGoal(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id,
            @RequestBody UpdateReadingGoalRequest request) {
        return statsService.updateGoal(jwt.getSubject(), id, request);
    }

    @DeleteMapping("/goals/{id}")
    @Operation(summary = "Soft-delete a reading goal (sets isActive=false)")
    public Mono<ApiResponse<Void>> deleteGoal(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id) {
        return statsService.deleteGoal(jwt.getSubject(), id);
    }
}
