package com.ebook.backend.book.service.impl;

import com.ebook.backend.book.dto.*;
import com.ebook.backend.book.entity.Book;
import com.ebook.backend.book.entity.BookCategory;
import com.ebook.backend.book.repository.BookCategoryRepository;
import com.ebook.backend.book.repository.BookRepository;
import com.ebook.backend.book.service.BookService;
import com.ebook.backend.borrow.dto.ScanResponse;
import com.ebook.backend.borrow.service.BorrowService;
import com.ebook.backend.category.repository.CategoryRepository;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.review.entity.Review;
import com.ebook.backend.review.repository.ReviewRepository;
import com.ebook.backend.storage.dto.ChapterResponse;
import com.ebook.backend.storage.dto.PresignedUrlResponse;
import com.ebook.backend.storage.service.FileDeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookServiceImpl implements BookService {

    private final BookRepository bookRepository;
    private final BookCategoryRepository bookCategoryRepository;
    private final CategoryRepository categoryRepository;
    private final ReviewRepository reviewRepository;
    private final BorrowService borrowService;
    private final FileDeliveryService fileDeliveryService;

    private static final int DEFAULT_LIMIT = 20;

    @Override
    public Mono<ApiResponse<List<BookListItemResponse>>> getBooks(BookFilterRequest filter) {
        int offset = filter.getOffset() != null ? filter.getOffset() : 0;
        int limit = filter.getLimit() != null ? filter.getLimit() : DEFAULT_LIMIT;

        Flux<Book> booksFlux;
        Mono<Long> countMono;

        if (filter.getCategory() != null && !filter.getCategory().isBlank()) {
            booksFlux = bookRepository.findByCategoryId(filter.getCategory(), limit, offset);
            countMono = bookRepository.countByCategoryId(filter.getCategory());
        } else if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
            booksFlux = bookRepository.findByStatusPaginated(filter.getStatus(), limit, offset);
            countMono = bookRepository.countByStatus(filter.getStatus());
        } else {
            booksFlux = bookRepository.findAllPaginated(limit, offset);
            countMono = bookRepository.count();
        }

        if (filter.getFormat() != null && !filter.getFormat().isBlank()) {
            booksFlux = booksFlux.filter(book -> {
                List<String> formats = parseList(book.getFormats());
                return formats.contains(filter.getFormat());
            });
        }

        return booksFlux
                .map(this::toListItemResponse)
                .collectList()
                .zipWith(countMono)
                .map(tuple -> ApiResponse.withMeta(tuple.getT1(),
                        new ApiResponse.Meta(tuple.getT2(), limit, offset)));
    }

    @Override
    public Mono<ApiResponse<List<BookListItemResponse>>> getFeaturedBooks(int offset, int limit) {
        return bookRepository.findFeatured(limit, offset)
                .map(this::toListItemResponse)
                .collectList()
                .zipWith(bookRepository.countByIsFeaturedTrue())
                .map(tuple -> ApiResponse.withMeta(tuple.getT1(),
                        new ApiResponse.Meta(tuple.getT2(), limit, offset)));
    }

    @Override
    public Mono<ApiResponse<List<BookListItemResponse>>> getTrendingBooks(int offset, int limit) {
        return bookRepository.findTrending(limit, offset)
                .map(this::toListItemResponse)
                .collectList()
                .zipWith(bookRepository.countByIsTrendingTrue())
                .map(tuple -> ApiResponse.withMeta(tuple.getT1(),
                        new ApiResponse.Meta(tuple.getT2(), limit, offset)));
    }

    @Override
    public Mono<ApiResponse<List<BookListItemResponse>>> searchBooks(String query, String category, String format, int offset, int limit) {
        Flux<Book> booksFlux = bookRepository.search(query, query, null,
                (category != null && !category.isBlank()) ? category : null, limit, offset);

        if (format != null && !format.isBlank()) {
            booksFlux = booksFlux.filter(book -> parseList(book.getFormats()).contains(format));
        }

        Mono<Long> countMono = bookRepository.countSearch(query, query, null,
                (category != null && !category.isBlank()) ? category : null);

        return booksFlux
                .map(this::toListItemResponse)
                .collectList()
                .zipWith(countMono)
                .map(tuple -> ApiResponse.withMeta(tuple.getT1(),
                        new ApiResponse.Meta(tuple.getT2(), limit, offset)));
    }

    @Override
    public Mono<ApiResponse<List<BookListItemResponse>>> getSearchSuggestions(String query) {
        if (query == null || query.isBlank()) {
            return Mono.just(ApiResponse.success(java.util.Collections.emptyList()));
        }
        return bookRepository.findSuggestions(query, 5)
                .map(this::toListItemResponse)
                .collectList()
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<BookResponse>> getBookById(String id) {
        return bookRepository.findById(id)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Book not found")))
                .flatMap(this::toBookResponse)
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<List<BookListItemResponse>>> getSimilarBooks(String bookId, int offset, int limit) {
        return bookRepository.findSimilar(bookId, limit, offset)
                .map(this::toListItemResponse)
                .collectList()
                .map(list -> ApiResponse.withMeta(list,
                        new ApiResponse.Meta(list.size(), limit, offset)));
    }

    @Override
    public Mono<ApiResponse<List<ReviewResponse>>> getBookReviews(String bookId, int offset, int limit) {
        return reviewRepository.findByBookIdOrderByCreatedAtDesc(bookId, limit, offset)
                .map(this::toReviewResponse)
                .collectList()
                .zipWith(reviewRepository.countByBookId(bookId))
                .map(tuple -> ApiResponse.withMeta(tuple.getT1(),
                        new ApiResponse.Meta(tuple.getT2(), limit, offset)));
    }

    @Override
    public Mono<ApiResponse<ReviewResponse>> createReview(String bookId, String userId, String userName, String userAvatarUrl, CreateReviewRequest request) {
        return reviewRepository.existsByBookIdAndUserId(bookId, userId)
                .flatMap(exists -> {
                    if (exists) {
                        return Mono.error(new IllegalArgumentException("You have already reviewed this book"));
                    }
                    return bookRepository.findById(bookId)
                            .switchIfEmpty(Mono.error(new IllegalArgumentException("Book not found")));
                })
                .flatMap(book -> {
                    Review review = Review.builder()
                            .id(UUID.randomUUID().toString())
                            .bookId(bookId)
                            .userId(userId)
                            .userName(userName)
                            .userAvatarUrl(userAvatarUrl)
                            .rating(request.getRating())
                            .content(request.getContent())
                            .helpfulCount(0)
                            .createdAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .isNew(true)
                            .build();
                    return reviewRepository.save(review)
                            .flatMap(saved -> updateBookRating(bookId).thenReturn(saved));
                })
                .map(this::toReviewResponse)
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<BookSummaryResponse>> getBookSummary(String id) {
        return bookRepository.findById(id)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Book not found")))
                .map(book -> BookSummaryResponse.builder()
                        .id(book.getId())
                        .title(book.getTitle())
                        .summary(book.getSummary())
                        .keyPoints(parseList(book.getKeyPoints()))
                        .build())
                .map(ApiResponse::success);
    }

    private Mono<Void> updateBookRating(String bookId) {
        return reviewRepository.findByBookIdOrderByCreatedAtDesc(bookId, Integer.MAX_VALUE, 0)
                .collectList()
                .flatMap(reviews -> {
                    if (reviews.isEmpty()) return Mono.empty();
                    double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0);
                    return bookRepository.findById(bookId).flatMap(book -> {
                        book.setRating(BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP));
                        book.setRatingCount(reviews.size());
                        book.setUpdatedAt(LocalDateTime.now());
                        return bookRepository.save(book);
                    });
                })
                .then();
    }

    private Mono<BookResponse> toBookResponse(Book book) {
        return bookCategoryRepository.findByBookId(book.getId())
                .map(BookCategory::getCategoryId)
                .collectList()
                .flatMap(categoryIds -> categoryRepository.findAllById(categoryIds)
                        .map(cat -> BookResponse.CategoryInfo.builder()
                                .id(cat.getId())
                                .name(cat.getName())
                                .icon(cat.getIcon())
                                .build())
                        .collectList())
                .map(categories -> BookResponse.builder()
                        .id(book.getId())
                        .title(book.getTitle())
                        .author(book.getAuthor())
                        .coverUrl(book.getCoverUrl())
                        .description(book.getDescription())
                        .isbn(book.getIsbn())
                        .pageCount(book.getPageCount())
                        .publishedDate(book.getPublishedDate())
                        .publisher(book.getPublisher())
                        .language(book.getLanguage())
                        .rating(book.getRating())
                        .ratingCount(book.getRatingCount())
                        .formats(parseList(book.getFormats()))
                        .status(book.getStatus())
                        .availableCopies(book.getAvailableCopies())
                        .totalCopies(book.getTotalCopies())
                        .pdfUrl(book.getPdfUrl())
                        .audioUrl(book.getAudioUrl())
                        .durationMinutes(book.getDurationMinutes())
                        .narrator(book.getNarrator())
                        .shelfLocation(book.getShelfLocation())
                        .summary(book.getSummary())
                        .keyPoints(parseList(book.getKeyPoints()))
                        .categories(categories)
                        .createdAt(book.getCreatedAt())
                        .updatedAt(book.getUpdatedAt())
                        .build());
    }

    private BookListItemResponse toListItemResponse(Book book) {
        return BookListItemResponse.builder()
                .id(book.getId())
                .title(book.getTitle())
                .author(book.getAuthor())
                .coverUrl(book.getCoverUrl())
                .rating(book.getRating())
                .ratingCount(book.getRatingCount())
                .formats(parseList(book.getFormats()))
                .status(book.getStatus())
                .availableCopies(book.getAvailableCopies())
                .build();
    }

    private ReviewResponse toReviewResponse(Review review) {
        return ReviewResponse.builder()
                .id(review.getId())
                .bookId(review.getBookId())
                .userId(review.getUserId())
                .userName(review.getUserName())
                .userAvatarUrl(review.getUserAvatarUrl())
                .rating(review.getRating())
                .content(review.getContent())
                .helpfulCount(review.getHelpfulCount())
                .createdAt(review.getCreatedAt())
                .updatedAt(review.getUpdatedAt())
                .build();
    }

    private List<String> parseList(String value) {
        if (value == null || value.isBlank()) return Collections.emptyList();
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    @Override
    public Mono<ApiResponse<ScanResponse>> scanCode(String code) {
        return borrowService.scanCode(code);
    }

    @Override
    public Mono<ApiResponse<PresignedUrlResponse>> getPdfUrl(String bookId) {
        return fileDeliveryService.getPdfPresignedUrl(bookId);
    }

    @Override
    public Mono<ApiResponse<List<ChapterResponse>>> getChapters(String bookId) {
        return fileDeliveryService.getChapters(bookId);
    }

    @Override
    public Mono<ApiResponse<PresignedUrlResponse>> getAudioUrl(String bookId, String chapterId) {
        return fileDeliveryService.getAudioPresignedUrl(bookId, chapterId);
    }
}
