package com.ebook.backend.stats.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
@Schema(description = "Request to upsert daily reading stat")
public class UpsertReadingStatRequest {

    @NotNull(message = "Date is required")
    private LocalDate date;

    private Integer pagesRead;

    private Integer readingTimeMinutes;

    private Integer booksCompleted;
}
