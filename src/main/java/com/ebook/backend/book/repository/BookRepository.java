package com.ebook.backend.book.repository;

import com.ebook.backend.book.entity.Book;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface BookRepository extends ReactiveCrudRepository<Book, String> {

    @Query("SELECT * FROM books ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    Flux<Book> findAllPaginated(int limit, int offset);

    @Query("SELECT * FROM books WHERE is_featured = true ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    Flux<Book> findFeatured(int limit, int offset);

    @Query("SELECT * FROM books WHERE is_trending = true ORDER BY rating DESC LIMIT :limit OFFSET :offset")
    Flux<Book> findTrending(int limit, int offset);

    @Query("SELECT * FROM books WHERE status = :status ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    Flux<Book> findByStatusPaginated(String status, int limit, int offset);

    @Query("SELECT b.* FROM books b " +
            "LEFT JOIN book_categories bc ON b.id = bc.book_id " +
            "WHERE " +
            "(:title IS NULL OR LOWER(b.title) LIKE LOWER(CONCAT('%', :title, '%'))) AND " +
            "(:author IS NULL OR LOWER(b.author) LIKE LOWER(CONCAT('%', :author, '%'))) AND " +
            "(:isbn IS NULL OR b.isbn = :isbn) AND " +
            "(:categoryId IS NULL OR bc.category_id = :categoryId) " +
            "GROUP BY b.id " +
            "ORDER BY b.rating DESC LIMIT :limit OFFSET :offset")
    Flux<Book> search(String title, String author, String isbn, String categoryId, int limit, int offset);

    @Query("SELECT COUNT(DISTINCT b.id) FROM books b " +
            "LEFT JOIN book_categories bc ON b.id = bc.book_id " +
            "WHERE " +
            "(:title IS NULL OR LOWER(b.title) LIKE LOWER(CONCAT('%', :title, '%'))) AND " +
            "(:author IS NULL OR LOWER(b.author) LIKE LOWER(CONCAT('%', :author, '%'))) AND " +
            "(:isbn IS NULL OR b.isbn = :isbn) AND " +
            "(:categoryId IS NULL OR bc.category_id = :categoryId)")
    Mono<Long> countSearch(String title, String author, String isbn, String categoryId);

    @Query("SELECT DISTINCT b.* FROM books b " +
            "INNER JOIN book_categories bc ON b.id = bc.book_id " +
            "INNER JOIN book_categories bc2 ON bc.category_id = bc2.category_id " +
            "WHERE bc2.book_id = :bookId AND b.id != :bookId " +
            "LIMIT :limit OFFSET :offset")
    Flux<Book> findSimilar(String bookId, int limit, int offset);

    @Query("SELECT b.* FROM books b " +
            "INNER JOIN book_categories bc ON b.id = bc.book_id " +
            "WHERE bc.category_id = :categoryId " +
            "ORDER BY b.created_at DESC LIMIT :limit OFFSET :offset")
    Flux<Book> findByCategoryId(String categoryId, int limit, int offset);

    @Query("SELECT COUNT(*) FROM books b " +
            "INNER JOIN book_categories bc ON b.id = bc.book_id " +
            "WHERE bc.category_id = :categoryId")
    Mono<Long> countByCategoryId(String categoryId);

    Mono<Long> countByIsFeaturedTrue();

    Mono<Long> countByIsTrendingTrue();

    Mono<Long> countByStatus(String status);

    @Query("SELECT * FROM books WHERE " +
            "LOWER(title) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(author) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "ORDER BY rating DESC NULLS LAST, created_at DESC LIMIT :limit")
    Flux<Book> findSuggestions(String query, int limit);
}
