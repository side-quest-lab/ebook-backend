package com.ebook.backend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "Continue reading item with book info and progress")
public class ContinueReadingResponse {

    private String progressId;
    private String bookId;
    private String bookTitle;
    private String bookAuthor;
    private String coverUrl;
    private BigDecimal progressPercent;
    private Integer currentPage;
    private Integer currentChapter;
    private LocalDateTime lastReadAt;
}
