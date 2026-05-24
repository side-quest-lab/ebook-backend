package com.ebook.backend.storage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Audiobook chapter metadata")
public class ChapterResponse {

    private String id;
    private String title;
    private int durationSeconds;
    private String audioKey;
}
