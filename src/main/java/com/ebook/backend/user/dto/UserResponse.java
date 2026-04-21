package com.ebook.backend.user.dto;

import com.ebook.backend.auth.model.MembershipTier;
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
}
