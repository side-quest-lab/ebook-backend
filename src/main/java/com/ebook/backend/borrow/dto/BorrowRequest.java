package com.ebook.backend.borrow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Request to borrow a book")
public class BorrowRequest {

    @NotBlank(message = "Book ID is required")
    private String bookId;

    @NotBlank(message = "Format type is required")
    private String formatType;
}
