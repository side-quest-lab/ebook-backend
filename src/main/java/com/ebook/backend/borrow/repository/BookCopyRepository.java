package com.ebook.backend.borrow.repository;

import com.ebook.backend.borrow.entity.BookCopy;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface BookCopyRepository extends ReactiveCrudRepository<BookCopy, String> {

    Mono<BookCopy> findByCopyCode(String copyCode);

    Flux<BookCopy> findByBookIdAndFormatAndStatus(String bookId, String format, String status);

    Mono<Long> countByBookIdAndFormatAndStatus(String bookId, String format, String status);
}
