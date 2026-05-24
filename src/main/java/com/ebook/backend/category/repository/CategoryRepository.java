package com.ebook.backend.category.repository;

import com.ebook.backend.category.entity.Category;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface CategoryRepository extends ReactiveCrudRepository<Category, String> {
}
