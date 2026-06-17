package com.ebook.backend.borrow.service;

import com.ebook.backend.borrow.dto.*;
import com.ebook.backend.common.api_response.ApiResponse;
import reactor.core.publisher.Mono;

import java.util.List;

public interface BorrowService {

    Mono<ApiResponse<BorrowLimitsResponse>> getBorrowLimits(String userId);

    Mono<ApiResponse<List<BorrowResponse>>> getActiveBorrows(String userId);

    Mono<ApiResponse<List<BorrowResponse>>> getBorrowHistory(String userId, String status, int offset, int limit);

    Mono<ApiResponse<BorrowResponse>> borrowBook(String userId, BorrowRequest request);

    Mono<ApiResponse<BorrowResponse>> getBorrowById(String userId, String borrowId);

    Mono<ApiResponse<BorrowResponse>> returnBook(String userId, String borrowId);

    Mono<ApiResponse<BorrowResponse>> renewBorrow(String userId, String borrowId);

    Mono<ApiResponse<ScanResponse>> scanCode(String code);
}
