package com.ebook.backend.device.repository;

import com.ebook.backend.device.entity.Device;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface DeviceRepository extends ReactiveCrudRepository<Device, String> {

    Mono<Device> findByUserIdAndToken(String userId, String token);

    Flux<Device> findByUserId(String userId);
}
