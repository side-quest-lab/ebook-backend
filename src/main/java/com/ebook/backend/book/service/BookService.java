package com.ebook.backend.book.service;

import com.ebook.backend.book.dto.*;
import com.ebook.backend.borrow.dto.ScanResponse;
import com.ebook.backend.common.api_response.ApiResponse;
import reactor.core.publisher.Mono;

public interface BookService {

    Mono<ApiResponse<java.util.List<BookListItemResponse>>> getBooks(BookFilterRequest filter);

    Mono<ApiResponse<java.util.List<BookListItemResponse>>> getFeaturedBooks(int offset, int limit);

    Mono<ApiResponse<java.util.List<BookListItemResponse>>> getTrendingBooks(int offset, int limit);

    Mono<ApiResponse<java.util.List<BookListItemResponse>>> searchBooks(String query, String category, String format, int offset, int limit);

    Mono<ApiResponse<BookResponse>> getBookById(String id);

    Mono<ApiResponse<java.util.List<BookListItemResponse>>> getSimilarBooks(String bookId, int offset, int limit);

    Mono<ApiResponse<java.util.List<ReviewResponse>>> getBookReviews(String bookId, int offset, int limit);

    Mono<ApiResponse<ReviewResponse>> createReview(String bookId, String userId, String userName, String userAvatarUrl, CreateReviewRequest request);

    Mono<ApiResponse<BookSummaryResponse>> getBookSummary(String id);

    Mono<ApiResponse<ScanResponse>> scanCode(String code);
}
