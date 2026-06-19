package com.ebook.backend.user.service;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.user.dto.*;
import reactor.core.publisher.Mono;

import java.util.List;

public interface UserService {

    Mono<ApiResponse<UserProfileResponse>> getProfile(String userId);

    Mono<ApiResponse<UserProfileResponse>> updateProfile(String userId, UpdateProfileRequest request);

    Mono<ApiResponse<List<UserLibraryItemResponse>>> getLibrary(String userId, String shelfType, int offset, int limit);

    Mono<ApiResponse<UserLibraryItemResponse>> addToLibrary(String userId, String bookId, String shelfType);

    Mono<ApiResponse<Void>> removeFromLibrary(String userId, String bookId, String shelfType);

    Mono<ApiResponse<List<UserLibraryItemResponse>>> setLibraryShelves(String userId, String bookId, SetShelvesRequest request);

    Mono<ApiResponse<List<ContinueReadingResponse>>> getContinueReading(String userId, int offset, int limit);

    Mono<ApiResponse<Void>> upsertReadingProgress(String userId, UpsertReadingProgressRequest request);
}
