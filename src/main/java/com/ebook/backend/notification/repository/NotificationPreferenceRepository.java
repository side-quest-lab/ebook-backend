package com.ebook.backend.notification.repository;

import com.ebook.backend.notification.entity.NotificationPreference;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface NotificationPreferenceRepository extends ReactiveCrudRepository<NotificationPreference, String> {

    Flux<NotificationPreference> findByUserId(String userId);

    Mono<NotificationPreference> findByUserIdAndType(String userId, String type);
}
