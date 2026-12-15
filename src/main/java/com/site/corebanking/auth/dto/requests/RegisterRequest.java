package com.site.corebanking.auth.dto.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import com.site.corebanking.auth.constants.CredentialRules;

import io.swagger.v3.oas.annotations.media.Schema;

public record RegisterRequest(
        @Schema(description = "Mã khách hàng do ngân hàng cấp", example = "792001414458")
        @NotBlank(message = "Customer number is required")
        String cusNo,

        @Schema(description = "CCCD đã đăng ký với ngân hàng", example = "079203001234")
        @NotBlank(message = "CCCD is required")
        String cccd,

        @Schema(description = "Số điện thoại đã đăng ký với ngân hàng", example = "0912345678")
        @NotBlank(message = "Phone is required")
        String phone,

        @Schema(description = "Không phân biệt hoa thường", example = "nguyenvana")
        @NotNull(message = "Username is required")
        @Pattern(regexp = CredentialRules.USERNAME_REGEX, message = CredentialRules.USERNAME_MESSAGE)
        String username,

        @Schema(example = "Matkhau123")
        @NotNull(message = "Password is required")
        @Pattern(regexp = CredentialRules.PASSWORD_REGEX, message = CredentialRules.PASSWORD_MESSAGE)
        String password) {
}
