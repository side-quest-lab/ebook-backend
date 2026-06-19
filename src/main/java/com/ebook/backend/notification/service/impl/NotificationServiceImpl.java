package com.ebook.backend.notification.service.impl;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.common.exception.NotFoundException;
import com.ebook.backend.notification.dto.NotificationMeta;
import com.ebook.backend.notification.dto.NotificationPreferenceResponse;
import com.ebook.backend.notification.dto.NotificationResponse;
import com.ebook.backend.notification.dto.UnreadCountResponse;
import com.ebook.backend.notification.dto.UpdateNotificationPreferenceRequest;
import com.ebook.backend.notification.entity.Notification;
import com.ebook.backend.notification.entity.NotificationPreference;
import com.ebook.backend.notification.repository.NotificationPreferenceRepository;
import com.ebook.backend.notification.repository.NotificationRepository;
import com.ebook.backend.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;

    @Override
    public Mono<ApiResponse<List<NotificationResponse>>> getNotifications(String userId, boolean unreadOnly, int offset, int limit) {
        return notificationRepository.findByUserId(userId, unreadOnly, limit, offset)
                .map(this::toResponse)
                .collectList()
                .zipWith(notificationRepository.countByUserId(userId, unreadOnly))
                .zipWith(notificationRepository.countByUserIdAndIsReadFalse(userId))
                .map(tuple -> {
                    var dataAndTotal = tuple.getT1();
                    long unreadCount = tuple.getT2();
                    return ApiResponse.withMeta(dataAndTotal.getT1(),
                            new NotificationMeta(dataAndTotal.getT2(), limit, offset, unreadCount));
                });
    }

    @Override
    public Mono<ApiResponse<UnreadCountResponse>> getUnreadCount(String userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId)
                .map(count -> ApiResponse.success(new UnreadCountResponse(count), "ok"));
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

    @Override
    public Mono<NotificationResponse> createNotification(
            String userId,
            String type,
            String title,
            String body,
            String actionId,
            String actionType) {
        LocalDateTime now = LocalDateTime.now();
        Notification notification = Notification.builder()
                .id(UUID.randomUUID().toString())
                .userId(userId)
                .type(type)
                .title(title)
                .body(body)
                .isRead(false)
                .actionId(actionId)
                .actionType(actionType)
                .createdAt(now)
                .updatedAt(now)
                .isNew(true)
                .build();
        return notificationRepository.save(notification).map(this::toResponse);
    }

    @Override
    public Mono<ApiResponse<List<NotificationPreferenceResponse>>> getNotificationPreferences(String userId) {
        return notificationPreferenceRepository.findByUserId(userId)
                .map(pref -> NotificationPreferenceResponse.builder()
                        .type(pref.getType())
                        .enabled(pref.getEnabled() != null ? pref.getEnabled() : true)
                        .build())
                .collectList()
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<NotificationPreferenceResponse>> updateNotificationPreference(
            String userId, UpdateNotificationPreferenceRequest request) {
        return notificationPreferenceRepository.findByUserIdAndType(userId, request.getType())
                .flatMap(existing -> {
                    if (request.getEnabled() != null) existing.setEnabled(request.getEnabled());
                    existing.setUpdatedAt(LocalDateTime.now());
                    return notificationPreferenceRepository.save(existing);
                })
                .switchIfEmpty(Mono.defer(() -> {
                    NotificationPreference pref = NotificationPreference.builder()
                            .id(UUID.randomUUID().toString())
                            .userId(userId)
                            .type(request.getType())
                            .enabled(request.getEnabled() != null ? request.getEnabled() : true)
                            .createdAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .isNew(true)
                            .build();
                    return notificationPreferenceRepository.save(pref);
                }))
                .map(pref -> ApiResponse.success(
                        NotificationPreferenceResponse.builder()
                                .type(pref.getType())
                                .enabled(pref.getEnabled())
                                .build()));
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
