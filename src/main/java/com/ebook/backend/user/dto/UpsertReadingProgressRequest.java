package com.ebook.backend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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

    @Min(value = 0, message = "durationSeconds must be >= 0")
    @Schema(description = "Optional reading duration in seconds; rolled up into today's ReadingStat.readingTimeMinutes")
    private Integer durationSeconds;

    @Schema(description = "Optional status: 'finished' or 'abandoned' marks continue-reading as done",
            allowableValues = {"finished", "abandoned"})
    @Pattern(regexp = "finished|abandoned", message = "Status must be one of: finished, abandoned")
    private String status;
}
