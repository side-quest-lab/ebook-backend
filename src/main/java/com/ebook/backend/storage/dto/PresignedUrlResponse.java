package com.ebook.backend.storage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Presigned URL response")
public class PresignedUrlResponse {

    private String url;

    private int expiresInSeconds;
}
