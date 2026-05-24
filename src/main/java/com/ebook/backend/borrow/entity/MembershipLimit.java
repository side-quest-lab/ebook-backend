package com.ebook.backend.borrow.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("membership_limits")
public class MembershipLimit {

    @Id
    @Column("tier")
    private String tier;

    @Column("max_physical_books")
    private Integer maxPhysicalBooks;

    @Column("max_digital_books")
    private Integer maxDigitalBooks;

    @Column("max_total_borrows")
    private Integer maxTotalBorrows;

    @Column("max_renewals")
    private Integer maxRenewals;

    @Column("borrow_duration_days")
    private Integer borrowDurationDays;

    @Column("daily_late_fee")
    private BigDecimal dailyLateFee;

    @Column("max_fee_per_book")
    private BigDecimal maxFeePerBook;

    @Column("replacement_fee")
    private BigDecimal replacementFee;
}
