package com.ebook.backend.book.controller;

import com.ebook.backend.book.dto.*;
import com.ebook.backend.book.service.BookService;
import com.ebook.backend.borrow.dto.ScanRequest;
import com.ebook.backend.borrow.dto.ScanResponse;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.storage.dto.ChapterResponse;
import com.ebook.backend.storage.dto.PresignedUrlResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
@Tag(name = "Books", description = "Book catalog APIs")
public class BookController {

    private final BookService bookService;

    @GetMapping
    @Operation(summary = "List books with filters and pagination")
    public Mono<ApiResponse<List<BookListItemResponse>>> getBooks(
        @RequestParam(required = false) String category,
        @RequestParam(required = false) String format,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) String order,
        @RequestParam(defaultValue = "0") int offset,
        @RequestParam(defaultValue = "20") int limit
    ) {
        BookFilterRequest filter = BookFilterRequest.builder()
            .category(category)
            .format(format)
            .status(status)
            .sort(sort)
            .order(order)
            .offset(offset)
            .limit(limit)
            .build();
        return bookService.getBooks(filter);
    }

    @GetMapping("/featured")
    @Operation(summary = "Get featured/staff pick books")
    public Mono<ApiResponse<List<BookListItemResponse>>> getFeaturedBooks(
        @RequestParam(defaultValue = "0") int offset,
        @RequestParam(defaultValue = "20") int limit
    ) {
        return bookService.getFeaturedBooks(offset, limit);
    }

    @GetMapping("/trending")
    @Operation(summary = "Get trending books")
    public Mono<ApiResponse<List<BookListItemResponse>>> getTrendingBooks(
        @RequestParam(defaultValue = "0") int offset,
        @RequestParam(defaultValue = "20") int limit
    ) {
        return bookService.getTrendingBooks(offset, limit);
    }

    @GetMapping("/search")
    @Operation(summary = "Search books by title, author, or ISBN")
    public Mono<ApiResponse<List<BookListItemResponse>>> searchBooks(
        @RequestParam String q,
        @RequestParam(required = false) String category,
        @RequestParam(required = false) String format,
        @RequestParam(defaultValue = "0") int offset,
        @RequestParam(defaultValue = "20") int limit
    ) {
        return bookService.searchBooks(q, category, format, offset, limit);
    }

    @GetMapping("/search/suggestions")
    @Operation(summary = "Get lightweight search suggestions (top 5 matches)")
    public Mono<ApiResponse<List<BookListItemResponse>>> searchSuggestions(
        @RequestParam String q
    ) {
        return bookService.getSearchSuggestions(q);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get book detail by ID")
    public Mono<ApiResponse<BookResponse>> getBookById(
        @PathVariable String id
    ) {
        return bookService.getBookById(id);
    }

    @GetMapping("/{id}/similar")
    @Operation(summary = "Get similar books (same categories)")
    public Mono<ApiResponse<List<BookListItemResponse>>> getSimilarBooks(
        @PathVariable String id,
        @RequestParam(defaultValue = "0") int offset,
        @RequestParam(defaultValue = "20") int limit
    ) {
        return bookService.getSimilarBooks(id, offset, limit);
    }

    @GetMapping("/{id}/reviews")
    @Operation(summary = "Get reviews for a book")
    public Mono<ApiResponse<List<ReviewResponse>>> getBookReviews(
        @PathVariable String id,
        @RequestParam(defaultValue = "0") int offset,
        @RequestParam(defaultValue = "20") int limit
    ) {
        return bookService.getBookReviews(id, offset, limit);
    }

    @GetMapping("/{id}/summary")
    @Operation(summary = "Get book summary and key points")
    public Mono<ApiResponse<BookSummaryResponse>> getBookSummary(@PathVariable String id) {
        return bookService.getBookSummary(id);
    }

    @PostMapping("/scan")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Scan QR code to lookup book/copy")
    public Mono<ApiResponse<ScanResponse>> scanCode(@Valid @RequestBody ScanRequest request) {
        return bookService.scanCode(request.getCode());
    }

    @PostMapping("/{id}/reviews")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Submit a review for a book")
    public Mono<ApiResponse<ReviewResponse>> createReview(
        @PathVariable String id,
        @Valid @RequestBody CreateReviewRequest request,
        @AuthenticationPrincipal Jwt jwt
    ) {
        String userName = jwt.getClaimAsString("preferred_username");
        if (userName == null) {
            Object given = jwt.getClaim("given_name");
            Object family = jwt.getClaim("family_name");
            String first = given != null ? given.toString() : "";
            String last = family != null ? family.toString() : "";
            userName = (first + " " + last).trim();
        }
        String avatarUrl = jwt.getClaimAsString("avatar_url");
        return bookService.createReview(
            id,
            jwt.getSubject(),
            userName,
            avatarUrl,
            request
        );
    }

    @GetMapping("/{id}/pdf")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get presigned URL for book PDF")
    public Mono<ApiResponse<PresignedUrlResponse>> getPdf(@PathVariable String id) {
        return bookService.getPdfUrl(id);
    }

    @GetMapping("/{id}/chapters")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get audiobook chapter list")
    public Mono<ApiResponse<List<ChapterResponse>>> getChapters(@PathVariable String id) {
        return bookService.getChapters(id);
    }

    @GetMapping("/{id}/audio/{chapterId}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get presigned URL for audiobook chapter")
    public Mono<ApiResponse<PresignedUrlResponse>> getAudio(
            @PathVariable String id,
            @PathVariable String chapterId) {
        return bookService.getAudioUrl(id, chapterId);
    }
}
