package com.ebook.backend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Request to add a book to user library")
public class AddToLibraryRequest {

    @NotBlank(message = "Shelf type is required")
    private String shelfType;
}
