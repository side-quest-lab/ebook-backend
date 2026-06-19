package com.ebook.backend.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@AllArgsConstructor
@Schema(description = "Notification preference for a single type")
public class NotificationPreferenceResponse {

    private String type;
    private Boolean enabled;
}
