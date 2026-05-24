package com.ebook.backend.stats.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "Achievement response with unlock status")
public class AchievementResponse {

    private String id;
    private String name;
    private String description;
    private String iconUrl;
    private String category;
    private Integer threshold;
    private Boolean unlocked;
    private LocalDateTime unlockedAt;
}
