package com.ebook.backend.device.controller;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.device.dto.DeviceResponse;
import com.ebook.backend.device.dto.RegisterDeviceRequest;
import com.ebook.backend.device.service.DeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/users/devices")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Devices", description = "Push notification device registration APIs")
public class DeviceController {

    private final DeviceService deviceService;

    @PostMapping
    @Operation(summary = "Register or update a push notification device")
    public Mono<ApiResponse<DeviceResponse>> registerDevice(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RegisterDeviceRequest request) {
        return deviceService.registerDevice(jwt.getSubject(), request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Unregister a push notification device")
    public Mono<ApiResponse<Void>> unregisterDevice(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id) {
        return deviceService.unregisterDevice(jwt.getSubject(), id);
    }
}
