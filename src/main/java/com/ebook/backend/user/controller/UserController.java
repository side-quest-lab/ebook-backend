package com.ebook.backend.user.controller;

import com.ebook.backend.common.api_response.ApiResponse;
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
@Tag(name = "Users", description = "User profile and library APIs")
public class UserController {

    private final UserService userService;

    @GetMapping("/profile")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get current user profile with stats")
    public Mono<ApiResponse<UserProfileResponse>> getProfile(@AuthenticationPrincipal Jwt jwt) {
        return userService.getProfile(jwt.getSubject());
    }

    @PatchMapping("/profile")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update current user profile")
    public Mono<ApiResponse<UserProfileResponse>> updateProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(jwt.getSubject(), request);
    }

    @GetMapping("/library")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get user's library, optionally filtered by shelf type")
    public Mono<ApiResponse<List<UserLibraryItemResponse>>> getLibrary(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String shelfType,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {
        return userService.getLibrary(jwt.getSubject(), shelfType, offset, limit);
    }

    @PostMapping("/library/{bookId}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Add a book to user's library")
    public Mono<ApiResponse<UserLibraryItemResponse>> addToLibrary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String bookId,
            @Valid @RequestBody AddToLibraryRequest request) {
        return userService.addToLibrary(jwt.getSubject(), bookId, request.getShelfType());
    }

    @DeleteMapping("/library/{bookId}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Remove a book from user's library")
    public Mono<ApiResponse<Void>> removeFromLibrary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String bookId,
            @RequestParam(required = false) String shelfType) {
        return userService.removeFromLibrary(jwt.getSubject(), bookId, shelfType);
    }

    @GetMapping("/continue-reading")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get books with reading progress for continue reading")
    public Mono<ApiResponse<List<ContinueReadingResponse>>> getContinueReading(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {
        return userService.getContinueReading(jwt.getSubject(), offset, limit);
    }

    @PostMapping("/reading-progress")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Upsert reading progress for a book")
    public Mono<ApiResponse<Void>> upsertReadingProgress(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpsertReadingProgressRequest request) {
        return userService.upsertReadingProgress(jwt.getSubject(), request);
    }
}
