package com.ebook.backend.notification.controller;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.notification.dto.NotificationResponse;
import com.ebook.backend.notification.dto.UnreadCountResponse;
import com.ebook.backend.notification.service.NotificationService;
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
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Notifications", description = "Notification APIs")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "List notifications, optionally filtered to unread only")
    public Mono<ApiResponse<List<NotificationResponse>>> getNotifications(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean unread,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {
        return notificationService.getNotifications(jwt.getSubject(), unread, offset, limit);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread notification count")
    public Mono<ApiResponse<UnreadCountResponse>> getUnreadCount(@AuthenticationPrincipal Jwt jwt) {
        return notificationService.getUnreadCount(jwt.getSubject());
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark a notification as read")
    public Mono<ApiResponse<NotificationResponse>> markAsRead(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id) {
        return notificationService.markAsRead(jwt.getSubject(), id);
    }

    @PostMapping("/read-all")
    @Operation(summary = "Mark all notifications as read")
    public Mono<ApiResponse<Void>> markAllAsRead(@AuthenticationPrincipal Jwt jwt) {
        return notificationService.markAllAsRead(jwt.getSubject());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a notification")
    public Mono<ApiResponse<Void>> deleteNotification(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id) {
        return notificationService.deleteNotification(jwt.getSubject(), id);
    }

    @GetMapping("/preferences")
    @Operation(summary = "Get the current user's notification preferences")
    public Mono<ApiResponse<List<com.ebook.backend.notification.dto.NotificationPreferenceResponse>>> getPreferences(
            @AuthenticationPrincipal Jwt jwt) {
        return notificationService.getNotificationPreferences(jwt.getSubject());
    }

    @PatchMapping("/preferences")
    @Operation(summary = "Upsert a notification preference for a type")
    public Mono<ApiResponse<com.ebook.backend.notification.dto.NotificationPreferenceResponse>> updatePreference(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody com.ebook.backend.notification.dto.UpdateNotificationPreferenceRequest request) {
        return notificationService.updateNotificationPreference(jwt.getSubject(), request);
    }
}
