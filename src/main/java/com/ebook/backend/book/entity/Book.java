package com.ebook.backend.book.entity;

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
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("books")
public class Book implements Persistable<String> {

    @Id
    @Column("id")
    private String id;

    @Column("title")
    private String title;

    @Column("author")
    private String author;

    @Column("cover_url")
    private String coverUrl;

    @Column("description")
    private String description;

    @Column("isbn")
    private String isbn;

    @Column("page_count")
    private Integer pageCount;

    @Column("published_date")
    private LocalDate publishedDate;

    @Column("publisher")
    private String publisher;

    @Column("language")
    private String language;

    @Column("rating")
    private BigDecimal rating;

    @Column("rating_count")
    private Integer ratingCount;

    @Column("formats")
    private String formats;

    @Column("status")
    private String status;

    @Column("available_copies")
    private Integer availableCopies;

    @Column("total_copies")
    private Integer totalCopies;

    @Column("pdf_url")
    private String pdfUrl;

    @Column("audio_url")
    private String audioUrl;

    @Column("duration_minutes")
    private Integer durationMinutes;

    @Column("narrator")
    private String narrator;

    @Column("shelf_location")
    private String shelfLocation;

    @Column("summary")
    private String summary;

    @Column("key_points")
    private String keyPoints;

    @Column("is_featured")
    private Boolean isFeatured;

    @Column("is_trending")
    private Boolean isTrending;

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
