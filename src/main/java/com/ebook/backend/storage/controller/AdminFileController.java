package com.ebook.backend.storage.controller;

import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.storage.dto.PresignedUrlResponse;
import com.ebook.backend.storage.service.FileDeliveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/admin/books")
@RequiredArgsConstructor
@Tag(name = "Admin - File Upload", description = "Admin file upload APIs")
public class AdminFileController {

    private final FileDeliveryService fileDeliveryService;

    @PostMapping("/{id}/cover")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get presigned URL to upload book cover")
    public Mono<ApiResponse<PresignedUrlResponse>> uploadCover(
            @PathVariable String id,
            @RequestParam(defaultValue = "image/jpeg") String contentType) {
        return fileDeliveryService.getUploadPresignedUrl(id, "cover", contentType);
    }

    @PostMapping("/{id}/pdf")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get presigned URL to upload book PDF")
    public Mono<ApiResponse<PresignedUrlResponse>> uploadPdf(
            @PathVariable String id,
            @RequestParam(defaultValue = "application/pdf") String contentType) {
        return fileDeliveryService.getUploadPresignedUrl(id, "pdf", contentType);
    }

    @PostMapping("/{id}/audio")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get presigned URL to upload audiobook files")
    public Mono<ApiResponse<PresignedUrlResponse>> uploadAudio(
            @PathVariable String id,
            @RequestParam(defaultValue = "audio/mpeg") String contentType) {
        return fileDeliveryService.getUploadPresignedUrl(id, "audio", contentType);
    }
}
