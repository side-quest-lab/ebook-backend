package com.ebook.backend.book.repository;

import com.ebook.backend.book.entity.BookCategory;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface BookCategoryRepository extends ReactiveCrudRepository<BookCategory, String> {

    Flux<BookCategory> findByBookId(String bookId);

    Flux<BookCategory> findByCategoryId(String categoryId);

    @Modifying
    @Query("DELETE FROM book_categories WHERE book_id = :bookId")
    Mono<Void> deleteByBookId(String bookId);
}
