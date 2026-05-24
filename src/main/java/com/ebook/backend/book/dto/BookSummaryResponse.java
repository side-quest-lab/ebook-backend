package com.ebook.backend.book.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
@Schema(description = "Book summary with key points")
public class BookSummaryResponse {

    private String id;
    private String title;
    private String summary;
    private List<String> keyPoints;
}
