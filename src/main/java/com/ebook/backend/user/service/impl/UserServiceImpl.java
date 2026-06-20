package com.ebook.backend.user.service.impl;

import com.ebook.backend.book.entity.Book;
import com.ebook.backend.book.repository.BookRepository;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.stats.service.StatsService;
import com.ebook.backend.user.dto.*;
import com.ebook.backend.user.entity.ReadingProgress;
import com.ebook.backend.user.entity.User;
import com.ebook.backend.user.entity.UserLibrary;
import com.ebook.backend.user.repository.ReadingProgressRepository;
import com.ebook.backend.user.repository.UserLibraryRepository;
import com.ebook.backend.user.repository.UserRepository;
import com.ebook.backend.user.service.UserService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserLibraryRepository userLibraryRepository;
    private final ReadingProgressRepository readingProgressRepository;
    private final BookRepository bookRepository;
    private final StatsService statsService;

    @Override
    public Mono<ApiResponse<UserProfileResponse>> getProfile(String userId) {
        return userRepository
            .findById(userId)
            .switchIfEmpty(
                Mono.error(new IllegalArgumentException("User not found"))
            )
            .map(this::toProfileResponse)
            .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<UserProfileResponse>> updateProfile(
        String userId,
        UpdateProfileRequest request
    ) {
        return userRepository
            .findById(userId)
            .switchIfEmpty(
                Mono.error(new IllegalArgumentException("User not found"))
            )
            .flatMap(user -> {
                if (request.getFirstName() != null) user.setFirstName(
                    request.getFirstName()
                );
                if (request.getLastName() != null) user.setLastName(
                    request.getLastName()
                );
                if (request.getBio() != null) user.setBio(request.getBio());
                if (request.getPhone() != null) user.setPhone(
                    request.getPhone()
                );
                if (request.getFavoriteGenres() != null) user.setFavoriteGenres(
                    request.getFavoriteGenres()
                );
                user.setUpdatedAt(LocalDateTime.now());
                return userRepository.save(user);
            })
            .map(this::toProfileResponse)
            .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<List<UserLibraryItemResponse>>> getLibrary(
        String userId,
        String shelfType,
        int offset,
        int limit
    ) {
        Flux<UserLibrary> libraryFlux;
        Mono<Long> countMono;
        if (shelfType != null && !shelfType.isBlank()) {
            libraryFlux = userLibraryRepository.findByUserIdAndShelfType(
                userId,
                shelfType
            );
            countMono = libraryFlux.count();
        } else {
            libraryFlux = userLibraryRepository.findByUserId(userId);
            countMono = libraryFlux.count();
        }

        Mono<List<UserLibrary>> pageMono = libraryFlux
            .skip(offset)
            .take(limit)
            .collectList();

        return pageMono
            .flatMap(page -> {
                List<String> bookIds = page.stream()
                    .map(UserLibrary::getBookId)
                    .collect(Collectors.toList());
                return bookRepository.findAllById(bookIds)
                    .collectMap(Book::getId, Function.identity())
                    .map(bookMap -> page.stream()
                        .map(item -> toLibraryItemResponse(item, bookMap.get(item.getBookId())))
                        .filter(java.util.Objects::nonNull)
                        .collect(Collectors.toList()));
            })
            .zipWith(countMono)
            .map(tuple ->
                ApiResponse.withMeta(
                    tuple.getT1(),
                    new ApiResponse.Meta(tuple.getT2(), limit, offset)
                )
            );
    }

    @Override
    public Mono<ApiResponse<UserLibraryItemResponse>> addToLibrary(
        String userId,
        String bookId,
        String shelfType
    ) {
        return userLibraryRepository
            .existsByUserIdAndBookIdAndShelfType(userId, bookId, shelfType)
            .flatMap(exists -> {
                if (exists) {
                    return Mono.error(
                        new IllegalArgumentException(
                            "Book already in this shelf"
                        )
                    );
                }
                return bookRepository
                    .findById(bookId)
                    .switchIfEmpty(
                        Mono.error(
                            new IllegalArgumentException("Book not found")
                        )
                    );
            })
            .flatMap(book -> {
                UserLibrary libraryItem = UserLibrary.builder()
                    .id(UUID.randomUUID().toString())
                    .userId(userId)
                    .bookId(bookId)
                    .shelfType(shelfType)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .isNew(true)
                    .build();
                return userLibraryRepository
                    .save(libraryItem)
                    .map(saved -> toLibraryItemResponse(saved, book));
            })
            .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<Void>> removeFromLibrary(
        String userId,
        String bookId,
        String shelfType
    ) {
        Mono<Void> deleteOp;
        if (shelfType != null && !shelfType.isBlank()) {
            deleteOp =
                userLibraryRepository.deleteByUserIdAndBookIdAndShelfType(
                    userId,
                    bookId,
                    shelfType
                );
        } else {
            deleteOp = userLibraryRepository.deleteByUserIdAndBookId(
                userId,
                bookId
            );
        }
        return deleteOp.thenReturn(
            ApiResponse.success(null, "Removed from library")
        );
    }

    @Override
    public Mono<ApiResponse<List<UserLibraryItemResponse>>> setLibraryShelves(
        String userId,
        String bookId,
        SetShelvesRequest request
    ) {
        return bookRepository
            .findById(bookId)
            .switchIfEmpty(Mono.error(new IllegalArgumentException("Book not found")))
            .flatMap(book ->
                userLibraryRepository
                    .deleteByUserIdAndBookId(userId, bookId)
                    .thenMany(Flux.fromIterable(
                        request.getShelfTypes() == null
                            ? List.of()
                            : request.getShelfTypes()
                    )
                    .filter(s -> s != null && !s.isBlank())
                    .distinct()
                    .flatMap(shelfType -> {
                        UserLibrary item = UserLibrary.builder()
                            .id(UUID.randomUUID().toString())
                            .userId(userId)
                            .bookId(bookId)
                            .shelfType(shelfType)
                            .createdAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .isNew(true)
                            .build();
                        return userLibraryRepository.save(item);
                    }))
                    .map(saved -> toLibraryItemResponse(saved, book))
                    .collectList()
                    .map(ApiResponse::success)
            );
    }

    @Override
    public Mono<ApiResponse<List<ContinueReadingResponse>>> getContinueReading(
        String userId,
        int offset,
        int limit
    ) {
        Mono<List<ReadingProgress>> pageMono = readingProgressRepository
            .findByUserIdPaginated(userId, limit, offset)
            .collectList();

        return pageMono
            .flatMap(page -> {
                List<String> bookIds = page.stream()
                    .map(ReadingProgress::getBookId)
                    .collect(Collectors.toList());
                return bookRepository.findAllById(bookIds)
                    .collectMap(Book::getId, Function.identity())
                    .map(bookMap -> page.stream()
                        .map(progress -> toContinueReadingResponse(progress, bookMap.get(progress.getBookId())))
                        .filter(java.util.Objects::nonNull)
                        .collect(Collectors.toList()));
            })
            .zipWith(readingProgressRepository.countByUserId(userId))
            .map(tuple ->
                ApiResponse.withMeta(
                    tuple.getT1(),
                    new ApiResponse.Meta(tuple.getT2(), limit, offset)
                )
            );
    }

    @Override
    public Mono<ApiResponse<Void>> upsertReadingProgress(
        String userId,
        UpsertReadingProgressRequest request
    ) {
        Mono<ReadingProgress> progressMono = bookRepository
            .findById(request.getBookId())
            .switchIfEmpty(
                Mono.error(new IllegalArgumentException("Book not found"))
            )
            .flatMap(book ->
                readingProgressRepository
                    .findByUserIdAndBookId(userId, request.getBookId())
                    .flatMap(existing -> {
                        if (
                            request.getProgressPercent() != null
                        ) existing.setProgressPercent(
                            request.getProgressPercent()
                        );
                        if (
                            request.getCurrentPage() != null
                        ) existing.setCurrentPage(request.getCurrentPage());
                        if (
                            request.getCurrentChapter() != null
                        ) existing.setCurrentChapter(
                            request.getCurrentChapter()
                        );
                        if (request.getStatus() != null) existing.setStatus(
                            request.getStatus()
                        );
                        existing.setLastReadAt(LocalDateTime.now());
                        existing.setUpdatedAt(LocalDateTime.now());
                        return readingProgressRepository.save(existing);
                    })
                    .switchIfEmpty(
                        Mono.defer(() -> {
                            ReadingProgress progress = ReadingProgress.builder()
                                .id(UUID.randomUUID().toString())
                                .userId(userId)
                                .bookId(request.getBookId())
                                .progressPercent(
                                    request.getProgressPercent() != null
                                        ? request.getProgressPercent()
                                        : java.math.BigDecimal.ZERO
                                )
                                .currentPage(
                                    request.getCurrentPage() != null
                                        ? request.getCurrentPage()
                                        : 0
                                )
                                .currentChapter(request.getCurrentChapter())
                                .status(request.getStatus())
                                .lastReadAt(LocalDateTime.now())
                                .createdAt(LocalDateTime.now())
                                .updatedAt(LocalDateTime.now())
                                .isNew(true)
                                .build();
                            return readingProgressRepository.save(progress);
                        })
                    )
            );

        return progressMono
            .flatMap(progress -> {
                if (
                    request.getDurationSeconds() != null &&
                    request.getDurationSeconds() > 0
                ) {
                    int minutes = (int) Math.ceil(
                        request.getDurationSeconds() / 60.0
                    );
                    return statsService
                        .incrementReadingTime(userId, LocalDate.now(), minutes)
                        .thenReturn(progress);
                }
                return Mono.just(progress);
            })
            .thenReturn(ApiResponse.success(null, "Reading progress updated"));
    }

    private UserProfileResponse toProfileResponse(User user) {
        return UserProfileResponse.builder()
            .id(user.getId())
            .firstName(user.getFirstName())
            .lastName(user.getLastName())
            .email(user.getEmail())
            .avatarUrl(user.getAvatarUrl())
            .tier(user.getTier())
            .bio(user.getBio())
            .phone(user.getPhone())
            .favoriteGenres(user.getFavoriteGenres())
            .booksRead(user.getBooksRead())
            .currentStreak(user.getCurrentStreak())
            .longestStreak(user.getLongestStreak())
            .totalReadingTimeMinutes(user.getTotalReadingTimeMinutes())
            .joinDate(user.getJoinDate())
            .build();
    }

    private UserLibraryItemResponse toLibraryItemResponse(
        UserLibrary item,
        Book book
    ) {
        if (book == null) return null;
        return UserLibraryItemResponse.builder()
            .id(item.getId())
            .bookId(book.getId())
            .title(book.getTitle())
            .author(book.getAuthor())
            .coverUrl(book.getCoverUrl())
            .shelfType(item.getShelfType())
            .addedAt(item.getCreatedAt())
            .build();
    }

    private ContinueReadingResponse toContinueReadingResponse(
        ReadingProgress progress,
        Book book
    ) {
        if (book == null) return null;
        return ContinueReadingResponse.builder()
            .progressId(progress.getId())
            .bookId(book.getId())
            .title(book.getTitle())
            .author(book.getAuthor())
            .coverUrl(book.getCoverUrl())
            .progressPercent(progress.getProgressPercent())
            .currentPage(progress.getCurrentPage())
            .currentChapter(progress.getCurrentChapter())
            .lastReadAt(progress.getLastReadAt())
            .build();
    }
}
