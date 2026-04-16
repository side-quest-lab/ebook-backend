package com.ebook.backend.user.entity;

import com.ebook.backend.auth.model.MembershipTier;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Data
@Table("users")
@Schema(description = "User entity representing application users")
public class User {
    @Id
    @Schema(description = "User unique identifier", example = "123e4567-e89b-12d3-a456-426614174000")
    private String id;

    @Schema(description = "Keycloak user ID", example = "123e4567-e89b-12d3-a456-426614174000")
    private String keycloakId;

    @Schema(description = "User full name", example = "John Doe")
    private String name;

    @Schema(description = "User email address", example = "john.doe@example.com")
    private String email;

    @Schema(description = "User avatar URL", example = "https://example.com/avatar.jpg")
    private String avatarUrl;

    @Schema(description = "User membership tier", example = "PREMIUM")
    private MembershipTier tier;

    @Schema(description = "User join date")
    private LocalDateTime joinDate;

    @Schema(description = "Record creation timestamp")
    private LocalDateTime createdAt;

    @Schema(description = "Record update timestamp")
    private LocalDateTime updatedAt;
}
