package com.ebook.backend.category.service;

import com.ebook.backend.category.dto.CategoryResponse;
import com.ebook.backend.category.repository.CategoryRepository;
import com.ebook.backend.common.api_response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public Mono<ApiResponse<java.util.List<CategoryResponse>>> getAllCategories() {
        return categoryRepository.findAll()
                .map(cat -> CategoryResponse.builder()
                        .id(cat.getId())
                        .name(cat.getName())
                        .icon(cat.getIcon())
                        .bookCount(cat.getBookCount())
                        .build())
                .collectList()
                .map(list -> ApiResponse.success(list, "Categories fetched"));
    }
}
