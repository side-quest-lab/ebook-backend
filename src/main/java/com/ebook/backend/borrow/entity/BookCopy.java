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

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("book_copies")
public class BookCopy implements Persistable<String> {

    @Id
    @Column("id")
    private String id;

    @Column("book_id")
    private String bookId;

    @Column("format")
    private String format;

    @Column("copy_code")
    private String copyCode;

    @Column("status")
    private String status;

    @Column("location")
    private String location;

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
