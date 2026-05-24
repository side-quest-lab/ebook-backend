package com.ebook.backend.borrow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Scan result with book and copy info")
public class ScanResponse {

    private String bookId;
    private String bookTitle;
    private String bookAuthor;
    private String coverUrl;
    private String copyId;
    private String copyCode;
    private String format;
    private String status;
    private String location;
}
