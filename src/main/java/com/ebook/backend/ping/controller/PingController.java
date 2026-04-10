package com.ebook.backend.ping.controller;

import com.ebook.backend.common.api_response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ping")
@Tag(name = "Health", description = "Health check endpoints")
public class PingController {
    @GetMapping
    @Operation(
            description = "Returns 'Pong' to verify API is running"
    )
    public ResponseEntity<ApiResponse<String>> ping() {
        return ResponseEntity.ok(ApiResponse.success("Pong"));
    }
}
