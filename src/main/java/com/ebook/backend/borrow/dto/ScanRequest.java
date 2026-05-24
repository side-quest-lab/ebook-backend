package com.ebook.backend.borrow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Request to scan a QR code")
public class ScanRequest {

    @NotBlank(message = "Code is required")
    private String code;
}
