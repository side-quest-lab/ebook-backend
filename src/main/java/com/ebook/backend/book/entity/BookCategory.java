package com.ebook.backend.book.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("book_categories")
public class BookCategory {

    @Id
    @Column("book_id")
    private String bookId;

    @Column("category_id")
    private String categoryId;
}
