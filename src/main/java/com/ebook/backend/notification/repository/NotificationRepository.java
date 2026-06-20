package com.ebook.backend.notification.repository;

import com.ebook.backend.notification.entity.Notification;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface NotificationRepository extends ReactiveCrudRepository<Notification, String> {

    @Query("SELECT * FROM notifications WHERE user_id = :userId AND (:unreadOnly = false OR is_read = false) ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    Flux<Notification> findByUserId(String userId, boolean unreadOnly, int limit, int offset);

    @Query("SELECT COUNT(*) FROM notifications WHERE user_id = :userId AND (:unreadOnly = false OR is_read = false)")
    Mono<Long> countByUserId(String userId, boolean unreadOnly);

    Mono<Long> countByUserIdAndIsReadFalse(String userId);

    @Modifying
    @Query("UPDATE notifications SET is_read = true, updated_at = NOW() WHERE user_id = :userId AND is_read = false")
    Mono<Void> markAllAsReadByUserId(String userId);
}
