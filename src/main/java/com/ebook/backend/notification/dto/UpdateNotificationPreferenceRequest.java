package com.ebook.backend.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Request to patch a notification preference")
public class UpdateNotificationPreferenceRequest {

    @NotBlank(message = "Type is required")
    private String type;

    private Boolean enabled;
}
