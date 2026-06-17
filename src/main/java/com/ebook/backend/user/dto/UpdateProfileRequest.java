package com.ebook.backend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Request to update user profile")
public class UpdateProfileRequest {

    private String firstName;

    private String lastName;

    private String bio;

    private String phone;

    private List<String> favoriteGenres;
}
