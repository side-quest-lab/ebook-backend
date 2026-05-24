package com.ebook.backend.banner.repository;

import com.ebook.backend.banner.entity.Banner;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

public interface BannerRepository extends ReactiveCrudRepository<Banner, String> {

    Flux<Banner> findByIsActiveTrueOrderByDisplayOrderAsc();
}
