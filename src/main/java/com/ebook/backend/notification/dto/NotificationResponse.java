package com.ebook.backend.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "Notification response")
public class NotificationResponse {

    private String id;
    private String type;
    private String title;
    private String body;
    private Boolean isRead;
    private String actionId;
    private String actionType;
    private LocalDateTime createdAt;
}
