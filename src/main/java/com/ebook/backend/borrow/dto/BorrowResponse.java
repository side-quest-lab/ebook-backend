package com.ebook.backend.borrow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "Borrow record response")
public class BorrowResponse {

    private String id;
    private String bookId;
    private String bookTitle;
    private String bookAuthor;
    private String coverUrl;
    private String copyId;
    private String formatType;
    private String status;
    private LocalDateTime borrowedAt;
    private LocalDateTime dueDate;
    private LocalDateTime returnedAt;
    private Integer renewalCount;
    private Integer maxRenewals;
    private BigDecimal lateFeePerDay;
    private BigDecimal totalFee;
    private Integer availableCopies;
}
