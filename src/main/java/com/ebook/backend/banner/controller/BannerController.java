package com.ebook.backend.banner.controller;

import com.ebook.backend.banner.dto.BannerResponse;
import com.ebook.backend.banner.service.BannerService;
import com.ebook.backend.common.api_response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/api/banners")
@RequiredArgsConstructor
@Tag(name = "Banners", description = "Banner APIs")
public class BannerController {

    private final BannerService bannerService;

    @GetMapping
    @Operation(summary = "Get active banners")
    public Mono<ApiResponse<List<BannerResponse>>> getActiveBanners() {
        return bannerService.getActiveBanners();
    }
}
