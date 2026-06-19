package com.ebook.backend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Request to replace the full shelf set for a book (PUT)")
public class SetShelvesRequest {

    @NotNull(message = "Shelf types are required")
    @Schema(description = "Complete list of shelf types for the book. Replaces all existing shelves.")
    private List<String> shelfTypes;
}
