package com.ebook.backend.banner.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Banner response")
public class BannerResponse {

    private String id;
    private String title;
    private String subtitle;
    private String imageUrl;
    private String bookId;
    private String actionUrl;
    private Integer displayOrder;
}
