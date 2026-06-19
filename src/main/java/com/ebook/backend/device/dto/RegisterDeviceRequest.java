package com.ebook.backend.device.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
@Schema(description = "Request to register a push notification device")
public class RegisterDeviceRequest {

    @NotBlank(message = "Platform is required")
    @Pattern(regexp = "ios|android", message = "Platform must be one of: ios, android")
    private String platform;

    @NotBlank(message = "Token is required")
    private String token;

    @Schema(description = "App version (e.g. 1.0.0+1)")
    private String appVersion;
}
