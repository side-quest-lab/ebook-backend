package com.ebook.backend.notification.dto;

import com.ebook.backend.common.api_response.ApiResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@Schema(description = "Pagination metadata including unread notification count")
public class NotificationMeta extends ApiResponse.Meta {

    @Schema(description = "Number of unread notifications", example = "7")
    private Long unreadCount;

    public NotificationMeta(long total, int limit, int offset, Long unreadCount) {
        super(total, limit, offset);
        this.unreadCount = unreadCount;
    }
}
