package com.ebook.backend.user.dto;

import com.ebook.backend.auth.model.MembershipTier;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserResponse {
    private String id;

    private String firstName;

    private String lastName;

    private String email;

    private String avatarUrl;

    private MembershipTier tier;

    @Schema(description = "Whether the user's email has been verified")
    private Boolean emailVerified;
}
