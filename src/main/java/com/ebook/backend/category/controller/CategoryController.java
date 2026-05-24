package com.ebook.backend.category.controller;

import com.ebook.backend.category.dto.CategoryResponse;
import com.ebook.backend.category.service.CategoryService;
import com.ebook.backend.common.api_response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
@Tag(name = "Categories", description = "Book category APIs")
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    @Operation(summary = "Get all categories")
    public Mono<ApiResponse<List<CategoryResponse>>> getAllCategories() {
        return categoryService.getAllCategories();
    }
}
