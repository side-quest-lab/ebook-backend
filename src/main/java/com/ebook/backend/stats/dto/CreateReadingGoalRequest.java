package com.ebook.backend.stats.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
@Schema(description = "Request to create or update a reading goal")
public class CreateReadingGoalRequest {

    @NotBlank(message = "Type is required")
    private String type;

    @NotNull(message = "Target value is required")
    private Integer targetValue;

    @NotNull(message = "Period start is required")
    private LocalDate periodStart;

    @NotNull(message = "Period end is required")
    private LocalDate periodEnd;
}
