package com.ebook.backend.auth.model;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "User membership tier")
public enum MembershipTier {
    @Schema(description = "Free tier user")
    FREE,

    @Schema(description = "Premium tier user with additional benefits")
    PREMIUM,

    @Schema(description = "VIP tier user with full benefits")
    VIP
}
