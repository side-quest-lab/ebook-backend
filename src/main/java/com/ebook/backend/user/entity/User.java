package com.ebook.backend.user.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("users")
@Schema
public class User implements Persistable<String> {

    @Id
    @Column("id")
    private String id;

    @Column("first_name")
    private String firstName;

    @Column("last_name")
    private String lastName;

    @Column("email")
    private String email;

    @Column("avatar_url")
    private String avatarUrl;

    @Column("tier")
    private String tier;

    @Column("bio")
    private String bio;

    @Column("phone")
    private String phone;

    @Column("favorite_genres")
    private java.util.List<String> favoriteGenres;

    @Column("books_read")
    private Integer booksRead;

    @Column("current_streak")
    private Integer currentStreak;

    @Column("longest_streak")
    private Integer longestStreak;

    @Column("total_reading_time_minutes")
    private Integer totalReadingTimeMinutes;

    @Column("join_date")
    private LocalDate joinDate;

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
