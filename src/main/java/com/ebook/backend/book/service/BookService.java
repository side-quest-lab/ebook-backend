package com.ebook.backend.book.service;

import com.ebook.backend.book.dto.*;
import com.ebook.backend.borrow.dto.ScanResponse;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.storage.dto.ChapterResponse;
import com.ebook.backend.storage.dto.PresignedUrlResponse;
import reactor.core.publisher.Mono;

import java.util.List;

public interface BookService {

    Mono<ApiResponse<List<BookListItemResponse>>> getBooks(BookFilterRequest filter);

    Mono<ApiResponse<List<BookListItemResponse>>> getFeaturedBooks(int offset, int limit);

    Mono<ApiResponse<List<BookListItemResponse>>> getTrendingBooks(int offset, int limit);

    Mono<ApiResponse<List<BookListItemResponse>>> searchBooks(String query, String category, String format, int offset, int limit);

    Mono<ApiResponse<List<BookListItemResponse>>> getSearchSuggestions(String query);

    Mono<ApiResponse<BookResponse>> getBookById(String id);

    Mono<ApiResponse<List<BookListItemResponse>>> getSimilarBooks(String bookId, int offset, int limit);

    Mono<ApiResponse<List<ReviewResponse>>> getBookReviews(String bookId, int offset, int limit);

    Mono<ApiResponse<ReviewResponse>> createReview(String bookId, String userId, String userName, String userAvatarUrl, CreateReviewRequest request);

    Mono<ApiResponse<BookSummaryResponse>> getBookSummary(String id);

    Mono<ApiResponse<ScanResponse>> scanCode(String code);

    Mono<ApiResponse<PresignedUrlResponse>> getPdfUrl(String bookId);

    Mono<ApiResponse<List<ChapterResponse>>> getChapters(String bookId);

    Mono<ApiResponse<PresignedUrlResponse>> getAudioUrl(String bookId, String chapterId);
}
