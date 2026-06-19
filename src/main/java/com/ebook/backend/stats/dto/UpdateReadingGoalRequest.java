package com.ebook.backend.stats.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

@Data
@Schema(description = "Request to patch a reading goal (any subset of fields)")
public class UpdateReadingGoalRequest {

    private String type;

    private Integer targetValue;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private Boolean isActive;
}
