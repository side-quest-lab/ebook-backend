package com.ebook.backend.notification.service.impl;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.notification.dto.NotificationResponse;
import com.ebook.backend.notification.entity.Notification;
import com.ebook.backend.notification.repository.NotificationRepository;
import com.ebook.backend.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;

    @Override
    public Mono<ApiResponse<List<NotificationResponse>>> getNotifications(String userId, boolean unreadOnly, int offset, int limit) {
        return notificationRepository.findByUserId(userId, unreadOnly, limit, offset)
                .map(this::toResponse)
                .collectList()
                .zipWith(notificationRepository.countByUserId(userId, unreadOnly))
                .map(tuple -> ApiResponse.withMeta(tuple.getT1(),
                        new ApiResponse.Meta(tuple.getT2(), limit, offset)));
    }

    @Override
    public Mono<ApiResponse<NotificationResponse>> markAsRead(String userId, String notificationId) {
        return notificationRepository.findById(notificationId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Notification not found")))
                .flatMap(notification -> {
                    if (!notification.getUserId().equals(userId)) {
                        return Mono.error(new IllegalArgumentException("Not your notification"));
                    }
                    notification.setIsRead(true);
                    notification.setUpdatedAt(LocalDateTime.now());
                    return notificationRepository.save(notification);
                })
                .map(this::toResponse)
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<Void>> markAllAsRead(String userId) {
        return notificationRepository.markAllAsReadByUserId(userId)
                .thenReturn(ApiResponse.success(null, "All notifications marked as read"));
    }

    @Override
    public Mono<ApiResponse<Void>> deleteNotification(String userId, String notificationId) {
        return notificationRepository.findById(notificationId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Notification not found")))
                .flatMap(notification -> {
                    if (!notification.getUserId().equals(userId)) {
                        return Mono.error(new IllegalArgumentException("Not your notification"));
                    }
                    return notificationRepository.delete(notification);
                })
                .thenReturn(ApiResponse.success(null, "Notification deleted"));
    }

    private NotificationResponse toResponse(Notification notification) {
        return NotificationResponse.builder()
                .id(notification.getId())
                .type(notification.getType())
                .title(notification.getTitle())
                .body(notification.getBody())
                .isRead(notification.getIsRead())
                .actionId(notification.getActionId())
                .actionType(notification.getActionType())
                .createdAt(notification.getCreatedAt())
                .build();
    }
}
