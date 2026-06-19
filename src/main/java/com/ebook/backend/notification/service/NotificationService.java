package com.ebook.backend.notification.service;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.notification.dto.NotificationResponse;
import com.ebook.backend.notification.dto.UnreadCountResponse;
import reactor.core.publisher.Mono;

import java.util.List;

public interface NotificationService {

    Mono<ApiResponse<List<NotificationResponse>>> getNotifications(String userId, boolean unreadOnly, int offset, int limit);

    Mono<ApiResponse<UnreadCountResponse>> getUnreadCount(String userId);

    Mono<ApiResponse<NotificationResponse>> markAsRead(String userId, String notificationId);

    Mono<ApiResponse<Void>> markAllAsRead(String userId);

    Mono<ApiResponse<Void>> deleteNotification(String userId, String notificationId);

    Mono<NotificationResponse> createNotification(
            String userId,
            String type,
            String title,
            String body,
            String actionId,
            String actionType);
}
