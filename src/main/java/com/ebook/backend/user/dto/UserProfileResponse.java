package com.ebook.backend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@Schema(description = "Full user profile with stats")
public class UserProfileResponse {

    private String id;
    private String firstName;
    private String lastName;
    private String email;
    private String avatarUrl;
    private String tier;
    private String bio;
    private String phone;
    private List<String> favoriteGenres;
    private Integer booksRead;
    private Integer currentStreak;
    private Integer longestStreak;
    private Integer totalReadingTimeMinutes;
    private LocalDate joinDate;
}
