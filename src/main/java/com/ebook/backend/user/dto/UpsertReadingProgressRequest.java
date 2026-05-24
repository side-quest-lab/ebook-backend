package com.ebook.backend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(description = "Request to upsert reading progress")
public class UpsertReadingProgressRequest {

    @NotNull(message = "Book ID is required")
    private String bookId;

    private BigDecimal progressPercent;

    private Integer currentPage;

    private Integer currentChapter;
}
