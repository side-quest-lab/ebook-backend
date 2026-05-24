package com.ebook.backend.borrow.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("borrows")
public class Borrow implements Persistable<String> {

    @Id
    @Column("id")
    private String id;

    @Column("user_id")
    private String userId;

    @Column("book_id")
    private String bookId;

    @Column("copy_id")
    private String copyId;

    @Column("format_type")
    private String formatType;

    @Column("status")
    private String status;

    @Column("borrowed_at")
    private LocalDateTime borrowedAt;

    @Column("due_date")
    private LocalDateTime dueDate;

    @Column("returned_at")
    private LocalDateTime returnedAt;

    @Column("qr_code_url")
    private String qrCodeUrl;

    @Column("renewal_count")
    private Integer renewalCount;

    @Column("max_renewals")
    private Integer maxRenewals;

    @Column("late_fee_per_day")
    private BigDecimal lateFeePerDay;

    @Column("total_fee")
    private BigDecimal totalFee;

    @Column("created_at")
    private LocalDateTime createdAt;

    @Column("updated_at")
    private LocalDateTime updatedAt;

    @Transient
    private boolean isNew;

    @Override
    public boolean isNew() {
        return isNew;
    }
}
