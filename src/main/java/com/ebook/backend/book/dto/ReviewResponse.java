package com.ebook.backend.book.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "Review response")
public class ReviewResponse {

    private String id;
    private String bookId;
    private String userId;
    private String userName;
    private String userAvatarUrl;
    private Integer rating;
    private String content;
    private Integer helpfulCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
