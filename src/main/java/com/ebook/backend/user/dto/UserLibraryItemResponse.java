package com.ebook.backend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "User library item with book info")
public class UserLibraryItemResponse {

    private String id;
    private String bookId;
    private String bookTitle;
    private String bookAuthor;
    private String coverUrl;
    private String shelfType;
    private LocalDateTime addedAt;
}
