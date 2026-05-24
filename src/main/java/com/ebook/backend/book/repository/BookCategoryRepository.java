package com.ebook.backend.book.repository;

import com.ebook.backend.book.entity.BookCategory;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

public interface BookCategoryRepository extends ReactiveCrudRepository<BookCategory, String> {

    Flux<BookCategory> findByBookId(String bookId);

    Flux<BookCategory> findByCategoryId(String categoryId);

    @Query("DELETE FROM book_categories WHERE book_id = :bookId")
    Flux<Void> deleteByBookId(String bookId);
}
