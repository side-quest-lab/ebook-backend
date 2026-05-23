package com.ebook.backend.review.entity;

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
@Table("reviews")
public class Review implements Persistable<String> {

    @Id
    @Column("id")
    private String id;

    @Column("book_id")
    private String bookId;

    @Column("user_id")
    private String userId;

    @Column("user_name")
    private String userName;

    @Column("user_avatar_url")
    private String userAvatarUrl;

    @Column("rating")
    private Integer rating;

    @Column("content")
    private String content;

    @Column("helpful_count")
    private Integer helpfulCount;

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
