package com.ebook.backend.borrow.controller;

import com.ebook.backend.borrow.dto.*;
import com.ebook.backend.borrow.service.BorrowService;
import com.ebook.backend.common.api_response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/api/borrows")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Borrows", description = "Book borrowing APIs")
public class BorrowController {

    private final BorrowService borrowService;

    @GetMapping("/limits")
    @Operation(summary = "Get borrow limits for user's membership tier")
    public Mono<ApiResponse<BorrowLimitsResponse>> getBorrowLimits(@AuthenticationPrincipal Jwt jwt) {
        return borrowService.getBorrowLimits(jwt.getSubject());
    }

    @GetMapping("/active")
    @Operation(summary = "Get user's active borrows")
    public Mono<ApiResponse<List<BorrowResponse>>> getActiveBorrows(@AuthenticationPrincipal Jwt jwt) {
        return borrowService.getActiveBorrows(jwt.getSubject());
    }

    @GetMapping
    @Operation(summary = "Get borrow history, optionally filtered by status")
    public Mono<ApiResponse<List<BorrowResponse>>> getBorrowHistory(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {
        return borrowService.getBorrowHistory(jwt.getSubject(), status, offset, limit);
    }

    @PostMapping
    @Operation(summary = "Borrow a book")
    public Mono<ApiResponse<BorrowResponse>> borrowBook(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BorrowRequest request) {
        return borrowService.borrowBook(jwt.getSubject(), request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single borrow record by ID")
    public Mono<ApiResponse<BorrowResponse>> getBorrowById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id) {
        return borrowService.getBorrowById(jwt.getSubject(), id);
    }

    @PostMapping("/{id}/return")
    @Operation(summary = "Return a borrowed book")
    public Mono<ApiResponse<BorrowResponse>> returnBook(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id) {
        return borrowService.returnBook(jwt.getSubject(), id);
    }

    @PostMapping("/{id}/renew")
    @Operation(summary = "Renew a borrow")
    public Mono<ApiResponse<BorrowResponse>> renewBorrow(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id) {
        return borrowService.renewBorrow(jwt.getSubject(), id);
    }
}
