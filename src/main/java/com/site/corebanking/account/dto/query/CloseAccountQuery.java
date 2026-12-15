package com.site.corebanking.account.dto.query;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

public record CloseAccountQuery(
        @Schema(description = "Lý do đóng tài khoản", example = "Khách hàng yêu cầu đóng")
        @NotBlank(message = "Reason is required")
        @Size(max = 255, message = "Reason must be at most 255 characters")
        String reason) {
}
