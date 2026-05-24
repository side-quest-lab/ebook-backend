package com.ebook.backend.storage.service;

import com.ebook.backend.book.entity.Book;
import com.ebook.backend.book.repository.BookRepository;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.config.FileStorageConfig;
import com.ebook.backend.storage.dto.ChapterResponse;
import com.ebook.backend.storage.dto.PresignedUrlResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileDeliveryService {

    private final FileStorageService fileStorageService;
    private final BookRepository bookRepository;
    private final FileStorageConfig config;

    public Mono<ApiResponse<PresignedUrlResponse>> getPdfPresignedUrl(String bookId) {
        return bookRepository.findById(bookId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Book not found")))
                .flatMap(book -> {
                    if (book.getPdfUrl() == null || book.getPdfUrl().isBlank()) {
                        return Mono.error(new IllegalArgumentException("PDF not available for this book"));
                    }
                    return fileStorageService.generatePresignedGetUrl(book.getPdfUrl());
                })
                .map(url -> PresignedUrlResponse.builder()
                        .url(url)
                        .expiresInSeconds(config.getPresignedUrlExpirationMinutes() * 60)
                        .build())
                .map(ApiResponse::success);
    }

    public Mono<ApiResponse<List<ChapterResponse>>> getChapters(String bookId) {
        return bookRepository.findById(bookId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Book not found")))
                .flatMap(book -> {
                    if (book.getAudioUrl() == null || book.getAudioUrl().isBlank()) {
                        return Mono.error(new IllegalArgumentException("Audiobook not available for this book"));
                    }
                    List<ChapterResponse> chapters = buildChapterList(book);
                    return Mono.just(chapters);
                })
                .map(ApiResponse::success);
    }

    public Mono<ApiResponse<PresignedUrlResponse>> getAudioPresignedUrl(String bookId, String chapterId) {
        return bookRepository.findById(bookId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Book not found")))
                .flatMap(book -> {
                    if (book.getAudioUrl() == null || book.getAudioUrl().isBlank()) {
                        return Mono.error(new IllegalArgumentException("Audiobook not available for this book"));
                    }
                    String audioKey = book.getAudioUrl() + "/" + chapterId + ".mp3";
                    return fileStorageService.generatePresignedGetUrl(audioKey);
                })
                .map(url -> PresignedUrlResponse.builder()
                        .url(url)
                        .expiresInSeconds(config.getPresignedUrlExpirationMinutes() * 60)
                        .build())
                .map(ApiResponse::success);
    }

    public Mono<ApiResponse<PresignedUrlResponse>> getUploadPresignedUrl(String bookId, String fileType, String contentType) {
        String key = switch (fileType) {
            case "cover" -> "covers/" + bookId + "/cover.jpg";
            case "pdf" -> "pdfs/" + bookId + "/book.pdf";
            case "audio" -> "audio/" + bookId + "/";
            default -> throw new IllegalArgumentException("Invalid file type: " + fileType);
        };

        return fileStorageService.generatePresignedPutUrl(key, contentType)
                .map(url -> PresignedUrlResponse.builder()
                        .url(url)
                        .expiresInSeconds(config.getPresignedUrlExpirationMinutes() * 60)
                        .build())
                .map(ApiResponse::success);
    }

    private List<ChapterResponse> buildChapterList(Book book) {
        List<ChapterResponse> chapters = new ArrayList<>();
        int totalMinutes = book.getDurationMinutes() != null ? book.getDurationMinutes() : 0;
        int chapterCount = Math.max(1, totalMinutes / 15);
        for (int i = 1; i <= chapterCount; i++) {
            chapters.add(ChapterResponse.builder()
                    .id(String.valueOf(i))
                    .title("Chapter " + i)
                    .durationSeconds(15 * 60)
                    .audioKey(book.getAudioUrl() + "/" + i + ".mp3")
                    .build());
        }
        return chapters;
    }
}
