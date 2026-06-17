package com.ebook.backend.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Unread notification count")
public class UnreadCountResponse {

    @Schema(description = "Number of unread notifications", example = "7")
    private Long count;
}
