package com.site.corebanking.account.dto.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

public record ChangeOwnAccountStatusRequest(
        @Schema(description = "Lý do khóa hoặc mở khóa", example = "Mất điện thoại")
        @NotBlank(message = "Reason is required")
        @Size(max = 255, message = "Reason must be at most 255 characters")
        String reason) {
}
