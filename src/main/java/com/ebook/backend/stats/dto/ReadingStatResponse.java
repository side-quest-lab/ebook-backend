package com.ebook.backend.stats.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
@Schema(description = "Reading stat for a single day")
public class ReadingStatResponse {

    private String id;
    private LocalDate date;
    private Integer pagesRead;
    private Integer readingTimeMinutes;
    private Integer booksCompleted;
}
