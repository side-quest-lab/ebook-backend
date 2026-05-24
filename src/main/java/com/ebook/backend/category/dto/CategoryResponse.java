package com.ebook.backend.category.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Category response")
public class CategoryResponse {

    private String id;
    private String name;
    private String icon;
    private Integer bookCount;
}
