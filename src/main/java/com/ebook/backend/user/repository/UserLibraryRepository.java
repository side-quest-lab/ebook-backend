package com.ebook.backend.user.repository;

import com.ebook.backend.user.entity.UserLibrary;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UserLibraryRepository extends ReactiveCrudRepository<UserLibrary, String> {

    Flux<UserLibrary> findByUserId(String userId);

    Flux<UserLibrary> findByUserIdAndShelfType(String userId, String shelfType);

    @Modifying
    @Query("DELETE FROM user_library WHERE user_id = :userId AND book_id = :bookId AND shelf_type = :shelfType")
    Mono<Void> deleteByUserIdAndBookIdAndShelfType(String userId, String bookId, String shelfType);

    @Modifying
    @Query("DELETE FROM user_library WHERE user_id = :userId AND book_id = :bookId")
    Mono<Void> deleteByUserIdAndBookId(String userId, String bookId);

    Mono<Boolean> existsByUserIdAndBookIdAndShelfType(String userId, String bookId, String shelfType);

    Flux<UserLibrary> findByUserIdAndBookId(String userId, String bookId);

    @Query("SELECT ul.id, ul.user_id, ul.book_id, ul.shelf_type, ul.created_at, ul.updated_at " +
            "FROM user_library ul " +
            "WHERE ul.user_id = :userId " +
            "ORDER BY ul.created_at DESC LIMIT :limit OFFSET :offset")
    Flux<UserLibrary> findByUserIdPaginated(String userId, int limit, int offset);

    @Query("SELECT COUNT(*) FROM user_library WHERE user_id = :userId")
    Mono<Long> countByUserId(String userId);
}
