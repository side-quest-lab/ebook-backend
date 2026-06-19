package com.ebook.backend.device.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Registered device response")
public class DeviceResponse {

    @Schema(description = "Device UUID")
    private String id;
}
