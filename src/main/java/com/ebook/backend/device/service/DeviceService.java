package com.ebook.backend.device.service;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.device.dto.DeviceResponse;
import com.ebook.backend.device.dto.RegisterDeviceRequest;
import com.ebook.backend.common.exception.NotFoundException;
import com.ebook.backend.device.entity.Device;
import com.ebook.backend.device.repository.DeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository deviceRepository;

    public Mono<ApiResponse<DeviceResponse>> registerDevice(String userId, RegisterDeviceRequest request) {
        return deviceRepository.findByUserIdAndToken(userId, request.getToken())
                .flatMap(existing -> {
                    existing.setPlatform(request.getPlatform());
                    if (request.getAppVersion() != null) {
                        existing.setAppVersion(request.getAppVersion());
                    }
                    existing.setUpdatedAt(LocalDateTime.now());
                    return deviceRepository.save(existing)
                            .map(device -> ApiResponse.success(new DeviceResponse(device.getId()), "Device registered"));
                })
                .switchIfEmpty(Mono.defer(() -> {
                    Device device = Device.builder()
                            .id(UUID.randomUUID().toString())
                            .userId(userId)
                            .platform(request.getPlatform())
                            .token(request.getToken())
                            .appVersion(request.getAppVersion())
                            .createdAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .isNew(true)
                            .build();
                    return deviceRepository.save(device)
                            .map(saved -> ApiResponse.success(new DeviceResponse(saved.getId()), "Device registered"));
                }));
    }

    public Mono<ApiResponse<Void>> unregisterDevice(String userId, String deviceId) {
        return deviceRepository.findById(deviceId)
                .switchIfEmpty(Mono.error(new NotFoundException("Device", deviceId)))
                .flatMap(device -> {
                    if (!device.getUserId().equals(userId)) {
                        return Mono.error(new AccessDeniedException("Not your device"));
                    }
                    return deviceRepository.delete(device);
                })
                .thenReturn(ApiResponse.success(null, "Device unregistered"));
    }

    public Flux<String> getDeviceTokensByUserId(String userId) {
        return deviceRepository.findByUserId(userId).map(Device::getToken);
    }
}
