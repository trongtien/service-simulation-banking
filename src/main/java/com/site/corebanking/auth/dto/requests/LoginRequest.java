package com.site.corebanking.auth.dto.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.site.corebanking.core.enums.OsTypeEnum;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginRequest(
        @Schema(example = "nguyenvana")
        @NotBlank(message = "Username is required")
        @Size(max = 50)
        String username,

        @Schema(example = "Matkhau123")
        @NotBlank(message = "Password is required")
        @Size(max = 72)
        String password,

        @Schema(description = "Loại thiết bị đăng nhập", example = "WEB")
        @NotNull(message = "OS type is required")
        OsTypeEnum osType) {
}
