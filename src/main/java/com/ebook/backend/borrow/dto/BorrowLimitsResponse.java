package com.ebook.backend.borrow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
@Schema(description = "Borrow limits for user's membership tier")
public class BorrowLimitsResponse {

    private String tier;
    private Integer maxPhysicalBooks;
    private Integer maxDigitalBooks;
    private Integer maxTotalBorrows;
    private Integer maxRenewals;
    private Integer borrowDurationDays;
    private BigDecimal dailyLateFee;
    private BigDecimal maxFeePerBook;
    private BigDecimal replacementFee;
    private Integer currentPhysicalBorrows;
    private Integer currentDigitalBorrows;
    private Integer currentTotalBorrows;
}
