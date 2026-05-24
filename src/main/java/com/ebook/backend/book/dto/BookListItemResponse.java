package com.ebook.backend.book.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@Schema(description = "Book list item for collection views")
public class BookListItemResponse {

    private String id;
    private String title;
    private String author;
    private String coverUrl;
    private BigDecimal rating;
    private Integer ratingCount;
    private List<String> formats;
    private String status;
    private Integer availableCopies;
}
