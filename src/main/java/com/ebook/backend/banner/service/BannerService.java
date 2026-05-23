package com.ebook.backend.banner.service;

import com.ebook.backend.banner.dto.BannerResponse;
import com.ebook.backend.banner.repository.BannerRepository;
import com.ebook.backend.common.api_response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class BannerService {

    private final BannerRepository bannerRepository;

    public Mono<ApiResponse<java.util.List<BannerResponse>>> getActiveBanners() {
        return bannerRepository.findByIsActiveTrueOrderByDisplayOrderAsc()
                .map(banner -> BannerResponse.builder()
                        .id(banner.getId())
                        .title(banner.getTitle())
                        .subtitle(banner.getSubtitle())
                        .imageUrl(banner.getImageUrl())
                        .bookId(banner.getBookId())
                        .actionUrl(banner.getActionUrl())
                        .displayOrder(banner.getDisplayOrder())
                        .build())
                .collectList()
                .map(list -> ApiResponse.success(list, "Banners fetched"));
    }
}
