package com.ebook.backend.book.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Filter parameters for book listing")
public class BookFilterRequest {

    @Schema(description = "Filter by category ID")
    private String category;

    @Schema(description = "Filter by format (pdf, audio, etc.)")
    private String format;

    @Schema(description = "Filter by status (available, unavailable, etc.)")
    private String status;

    @Schema(description = "Sort field (rating, created_at, title)")
    private String sort;

    @Schema(description = "Sort direction (asc, desc)")
    private String order;

    @Schema(description = "Page offset")
    private Integer offset;

    @Schema(description = "Page size limit")
    private Integer limit;
}
