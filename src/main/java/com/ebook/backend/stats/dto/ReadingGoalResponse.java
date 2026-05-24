package com.ebook.backend.stats.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
@Schema(description = "Reading goal response")
public class ReadingGoalResponse {

    private String id;
    private String type;
    private Integer targetValue;
    private Integer currentValue;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private Boolean isActive;
}
