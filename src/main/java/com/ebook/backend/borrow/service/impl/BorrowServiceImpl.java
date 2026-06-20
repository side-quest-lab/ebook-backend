package com.ebook.backend.borrow.service.impl;

import com.ebook.backend.borrow.dto.*;
import com.ebook.backend.borrow.entity.BookCopy;
import com.ebook.backend.borrow.entity.Borrow;
import com.ebook.backend.borrow.entity.MembershipLimit;
import com.ebook.backend.borrow.repository.BookCopyRepository;
import com.ebook.backend.borrow.repository.BorrowRepository;
import com.ebook.backend.borrow.repository.MembershipLimitRepository;
import com.ebook.backend.auth.service.KeycloakService;
import com.ebook.backend.borrow.service.BorrowService;
import com.ebook.backend.common.exception.EmailNotVerifiedException;
import com.ebook.backend.common.exception.FieldValidationException;
import com.ebook.backend.common.exception.NotFoundException;
import com.ebook.backend.book.entity.Book;
import com.ebook.backend.book.repository.BookRepository;
import com.ebook.backend.common.api_response.ApiResponse;
import com.ebook.backend.notification.service.NotificationService;
import com.ebook.backend.user.entity.User;
import com.ebook.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BorrowServiceImpl implements BorrowService {

    private final BorrowRepository borrowRepository;
    private final BookCopyRepository bookCopyRepository;
    private final BookRepository bookRepository;
    private final MembershipLimitRepository membershipLimitRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final KeycloakService keycloakService;

    @Override
    public Mono<ApiResponse<BorrowLimitsResponse>> getBorrowLimits(String userId) {
        return userRepository.findById(userId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("User not found")))
                .flatMap(user -> membershipLimitRepository.findById(user.getTier() != null ? user.getTier() : "FREE")
                        .defaultIfEmpty(defaultLimits())
                        .flatMap(limits -> buildLimitsResponse(user.getTier(), limits, userId)));
    }

    @Override
    public Mono<ApiResponse<List<BorrowResponse>>> getActiveBorrows(String userId) {
        return borrowRepository.findByUserIdAndStatus(userId, "active")
                .flatMap(this::toBorrowResponse)
                .collectList()
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<List<BorrowResponse>>> getBorrowHistory(String userId, String status, int offset, int limit) {
        var borrowsFlux = (status != null && !status.isBlank())
                ? borrowRepository.findByUserIdAndStatusPaginated(userId, status, limit, offset)
                : borrowRepository.findByUserIdPaginated(userId, limit, offset);

        var countMono = (status != null && !status.isBlank())
                ? borrowRepository.countByUserIdAndStatus(userId, status)
                : borrowRepository.countByUserId(userId);

        return borrowsFlux
                .flatMap(this::toBorrowResponse)
                .collectList()
                .zipWith(countMono)
                .map(tuple -> ApiResponse.withMeta(tuple.getT1(),
                        new ApiResponse.Meta(tuple.getT2(), limit, offset)));
    }

    @Override
    public Mono<ApiResponse<BorrowResponse>> borrowBook(String userId, BorrowRequest request) {
        return userRepository.findById(userId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("User not found")))
                .flatMap(user -> keycloakService.isEmailVerifiedByEmail(user.getEmail())
                        .flatMap(verified -> {
                            if (!verified) {
                                return Mono.error(new EmailNotVerifiedException(
                                        "Email must be verified before borrowing"));
                            }
                            return doBorrowBook(userId, request, user);
                        }));
    }

    private Mono<ApiResponse<BorrowResponse>> doBorrowBook(
            String userId, BorrowRequest request, User user) {
        return membershipLimitRepository.findById(user.getTier() != null ? user.getTier() : "FREE")
                .defaultIfEmpty(defaultLimits())
                .flatMap(limits -> enforceLimits(userId, request.getFormatType(), limits))
                .flatMap(_ -> bookRepository.findById(request.getBookId())
                        .switchIfEmpty(Mono.error(new IllegalArgumentException("Book not found")))
                        .flatMap(book -> {
                            if (!"physical".equals(request.getFormatType())
                                    && !hasFormat(book.getFormats(), request.getFormatType())) {
                                return Mono.error(new FieldValidationException(
                                        "formatType", "no " + request.getFormatType() + " copies available"));
                            }
                            Mono<Borrow> borrowMono = "physical".equals(request.getFormatType())
                                    ? borrowPhysicalBook(userId, book, request, user)
                                    : borrowDigitalBook(userId, book, request, user);
                            return borrowMono.flatMap(borrow ->
                                    notificationService
                                        .createNotification(
                                            userId,
                                            "borrow_approved",
                                            "Book borrowed",
                                            "You borrowed: " + book.getTitle(),
                                            borrow.getId(),
                                            "borrow"
                                        )
                                        .thenReturn(borrow));
                        }))
                .flatMap(this::toBorrowResponse)
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<BorrowResponse>> getBorrowById(String userId, String borrowId) {
        return borrowRepository.findById(borrowId)
                .switchIfEmpty(Mono.error(new NotFoundException("Borrow record", borrowId)))
                .flatMap(borrow -> {
                    if (!borrow.getUserId().equals(userId)) {
                        return Mono.error(new org.springframework.security.access.AccessDeniedException("Not your borrow record"));
                    }
                    return Mono.just(borrow);
                })
                .flatMap(this::toBorrowResponse)
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<BorrowResponse>> returnBook(String userId, String borrowId) {
        return borrowRepository.findById(borrowId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Borrow record not found")))
                .flatMap(borrow -> {
                    if (!borrow.getUserId().equals(userId)) {
                        return Mono.error(new IllegalArgumentException("Not your borrow record"));
                    }
                    if (!"active".equals(borrow.getStatus())) {
                        return Mono.error(new IllegalArgumentException("Borrow is not active"));
                    }
                    borrow.setStatus("returned");
                    borrow.setReturnedAt(LocalDateTime.now());
                    borrow.setUpdatedAt(LocalDateTime.now());
                    return Mono.just(borrow);
                })
                .flatMap(borrow -> {
                    Mono<Borrow> borrowMono = borrowRepository.save(borrow);
                    if (borrow.getCopyId() != null) {
                        return bookCopyRepository.findById(borrow.getCopyId())
                                .flatMap(copy -> {
                                    copy.setStatus("available");
                                    copy.setUpdatedAt(LocalDateTime.now());
                                    return bookCopyRepository.save(copy);
                                })
                                .then(borrowMono);
                    }
                    return borrowMono;
                })
                .flatMap(this::toBorrowResponse)
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<BorrowResponse>> renewBorrow(String userId, String borrowId) {
        return borrowRepository.findById(borrowId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Borrow record not found")))
                .flatMap(borrow -> {
                    if (!borrow.getUserId().equals(userId)) {
                        return Mono.error(new IllegalArgumentException("Not your borrow record"));
                    }
                    if (!"active".equals(borrow.getStatus())) {
                        return Mono.error(new IllegalArgumentException("Borrow is not active"));
                    }
                    if (borrow.getRenewalCount() >= borrow.getMaxRenewals()) {
                        return Mono.error(new IllegalArgumentException("Maximum renewals reached"));
                    }
                    return userRepository.findById(userId)
                            .flatMap(user -> membershipLimitRepository.findById(user.getTier() != null ? user.getTier() : "FREE"))
                            .flatMap(limits -> {
                                borrow.setRenewalCount(borrow.getRenewalCount() + 1);
                                borrow.setDueDate(borrow.getDueDate().plusDays(limits.getBorrowDurationDays()));
                                borrow.setUpdatedAt(LocalDateTime.now());
                                return borrowRepository.save(borrow);
                            });
                })
                .flatMap(this::toBorrowResponse)
                .map(ApiResponse::success);
    }

    @Override
    public Mono<ApiResponse<ScanResponse>> scanCode(String code) {
        return bookCopyRepository.findByCopyCode(code)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Invalid scan code")))
                .flatMap(copy -> bookRepository.findById(copy.getBookId())
                        .map(book -> ScanResponse.builder()
                                .bookId(book.getId())
                                .bookTitle(book.getTitle())
                                .bookAuthor(book.getAuthor())
                                .coverUrl(book.getCoverUrl())
                                .copyId(copy.getId())
                                .copyCode(copy.getCopyCode())
                                .format(copy.getFormat())
                                .status(copy.getStatus())
                                .location(copy.getLocation())
                                .build()))
                .map(ApiResponse::success);
    }

    private Mono<Void> enforceLimits(String userId, String formatType, MembershipLimit limits) {
        Mono<Long> currentCountMono;
        int maxAllowed;

        if ("physical".equals(formatType)) {
            currentCountMono = borrowRepository.countByUserIdAndFormatTypeAndStatus(userId, "physical", "active");
            maxAllowed = limits.getMaxPhysicalBooks();
        } else {
            currentCountMono = borrowRepository.countByUserIdAndFormatTypeAndStatus(userId, "digital", "active");
            maxAllowed = limits.getMaxDigitalBooks();
        }

        return currentCountMono.flatMap(current -> {
            if (current >= maxAllowed) {
                return Mono.error(new IllegalArgumentException(
                        "Borrow limit reached for " + formatType + " books (" + maxAllowed + ")"));
            }
            return Mono.empty();
        }).then();
    }

    private Mono<Borrow> borrowPhysicalBook(String userId, Book book, BorrowRequest request, User user) {
        return membershipLimitRepository.findById(user.getTier() != null ? user.getTier() : "FREE")
                .defaultIfEmpty(defaultLimits())
                .flatMap(limits -> bookCopyRepository.findByCopyCode(null)
                        .then(findAvailableCopy(book.getId(), request.getFormatType()))
                        .switchIfEmpty(Mono.error(new IllegalArgumentException("No available copies")))
                        .flatMap(copy -> {
                            copy.setStatus("borrowed");
                            copy.setUpdatedAt(LocalDateTime.now());
                            return bookCopyRepository.save(copy)
                                    .flatMap(savedCopy -> {
                                        int current = book.getAvailableCopies() != null ? book.getAvailableCopies() : 0;
                                        book.setAvailableCopies(Math.max(0, current - 1));
                                        book.setUpdatedAt(LocalDateTime.now());
                                        return bookRepository.save(book).thenReturn(savedCopy);
                                    })
                                    .map(savedCopy -> {
                                        LocalDateTime now = LocalDateTime.now();
                                        return Borrow.builder()
                                                .id(UUID.randomUUID().toString())
                                                .userId(userId)
                                                .bookId(book.getId())
                                                .copyId(copy.getId())
                                                .formatType(request.getFormatType())
                                                .status("active")
                                                .borrowedAt(now)
                                                .dueDate(now.plusDays(limits.getBorrowDurationDays()))
                                                .renewalCount(0)
                                                .maxRenewals(limits.getMaxRenewals())
                                                .lateFeePerDay(limits.getDailyLateFee())
                                                .totalFee(BigDecimal.ZERO)
                                                .createdAt(now)
                                                .updatedAt(now)
                                                .isNew(true)
                                                .build();
                                    });
                        })
                        .flatMap(borrowRepository::save));
    }

    private Mono<Borrow> borrowDigitalBook(String userId, Book book, BorrowRequest request, User user) {
        return membershipLimitRepository.findById(user.getTier() != null ? user.getTier() : "FREE")
                .defaultIfEmpty(defaultLimits())
                .map(limits -> {
                    LocalDateTime now = LocalDateTime.now();
                    return Borrow.builder()
                            .id(UUID.randomUUID().toString())
                            .userId(userId)
                            .bookId(book.getId())
                            .formatType(request.getFormatType())
                            .status("active")
                            .borrowedAt(now)
                            .dueDate(now.plusDays(limits.getBorrowDurationDays()))
                            .renewalCount(0)
                            .maxRenewals(limits.getMaxRenewals())
                            .lateFeePerDay(limits.getDailyLateFee())
                            .totalFee(BigDecimal.ZERO)
                            .createdAt(now)
                            .updatedAt(now)
                            .isNew(true)
                            .build();
                })
                .flatMap(borrowRepository::save);
    }

    private Mono<BookCopy> findAvailableCopy(String bookId, String formatType) {
        return bookCopyRepository.findByBookIdAndFormatAndStatus(bookId, formatType, "available")
                .take(1)
                .next();
    }

    private boolean hasFormat(String formats, String format) {
        if (formats == null || formats.isBlank() || format == null) {
            return false;
        }
        for (String f : formats.split(",")) {
            if (f.trim().equalsIgnoreCase(format)) {
                return true;
            }
        }
        return false;
    }

    private Mono<BorrowResponse> toBorrowResponse(Borrow borrow) {
        return bookRepository.findById(borrow.getBookId())
                .map(book -> BorrowResponse.builder()
                        .id(borrow.getId())
                        .bookId(book.getId())
                        .bookTitle(book.getTitle())
                        .bookAuthor(book.getAuthor())
                        .coverUrl(book.getCoverUrl())
                        .copyId(borrow.getCopyId())
                        .formatType(borrow.getFormatType())
                        .status(borrow.getStatus())
                        .borrowedAt(borrow.getBorrowedAt())
                        .dueDate(borrow.getDueDate())
                        .returnedAt(borrow.getReturnedAt())
                        .renewalCount(borrow.getRenewalCount())
                        .maxRenewals(borrow.getMaxRenewals())
                        .lateFeePerDay(borrow.getLateFeePerDay())
                        .totalFee(borrow.getTotalFee())
                        .availableCopies(book.getAvailableCopies())
                        .build());
    }

    private Mono<ApiResponse<BorrowLimitsResponse>> buildLimitsResponse(String tier, MembershipLimit limits, String userId) {
        Mono<Long> physicalMono = borrowRepository.countByUserIdAndFormatTypeAndStatus(userId, "physical", "active");
        Mono<Long> digitalMono = borrowRepository.countByUserIdAndFormatTypeAndStatus(userId, "digital", "active");
        Mono<Long> totalMono = borrowRepository.countByUserIdAndStatus(userId, "active");

        return Mono.zip(physicalMono, digitalMono, totalMono)
                .map(tuple -> BorrowLimitsResponse.builder()
                        .tier(tier)
                        .maxPhysicalBooks(limits.getMaxPhysicalBooks())
                        .maxDigitalBooks(limits.getMaxDigitalBooks())
                        .maxTotalBorrows(limits.getMaxTotalBorrows())
                        .maxRenewals(limits.getMaxRenewals())
                        .borrowDurationDays(limits.getBorrowDurationDays())
                        .dailyLateFee(limits.getDailyLateFee())
                        .maxFeePerBook(limits.getMaxFeePerBook())
                        .replacementFee(limits.getReplacementFee())
                        .currentPhysicalBorrows(tuple.getT1().intValue())
                        .currentDigitalBorrows(tuple.getT2().intValue())
                        .currentTotalBorrows(tuple.getT3().intValue())
                        .build())
                .map(ApiResponse::success);
    }

    private MembershipLimit defaultLimits() {
        return MembershipLimit.builder()
                .tier("FREE")
                .maxPhysicalBooks(2)
                .maxDigitalBooks(3)
                .maxTotalBorrows(3)
                .maxRenewals(1)
                .borrowDurationDays(14)
                .dailyLateFee(BigDecimal.valueOf(0.50))
                .maxFeePerBook(BigDecimal.valueOf(15.00))
                .replacementFee(BigDecimal.valueOf(25.00))
                .build();
    }
}
