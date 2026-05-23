package com.ebook.backend.banner.entity;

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
@Table("banners")
public class Banner implements Persistable<String> {

    @Id
    @Column("id")
    private String id;

    @Column("title")
    private String title;

    @Column("subtitle")
    private String subtitle;

    @Column("image_url")
    private String imageUrl;

    @Column("book_id")
    private String bookId;

    @Column("action_url")
    private String actionUrl;

    @Column("display_order")
    private Integer displayOrder;

    @Column("is_active")
    private Boolean isActive;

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
