package com.ebook.backend.book.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@Schema(description = "Full book detail response")
public class BookResponse {

    private String id;
    private String title;
    private String author;
    private String coverUrl;
    private String description;
    private String isbn;
    private Integer pageCount;
    private LocalDate publishedDate;
    private String publisher;
    private String language;
    private BigDecimal rating;
    private Integer ratingCount;
    private List<String> formats;
    private String status;
    private Integer availableCopies;
    private Integer totalCopies;
    private String pdfUrl;
    private String audioUrl;
    private Integer durationMinutes;
    private String narrator;
    private String shelfLocation;
    private String summary;
    private List<String> keyPoints;
    private List<CategoryInfo> categories;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Data
    @Builder
    public static class CategoryInfo {
        private String id;
        private String name;
        private String icon;
    }
}
