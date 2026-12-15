package com.site.corebanking.account.dto.requests;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

public record UpdateCustomerRequest(
        @Schema(example = "Nguyen Van B")
        @NotBlank(message = "Full name is required")
        @Size(max = 100)
        String fullName,

        @Schema(example = "0987654321")
        @NotBlank(message = "Phone is required")
        @Pattern(regexp = "^0[35789]\\d{8}$", message = "Phone must be a valid Vietnamese mobile number")
        String phone,

        @Schema(example = "b@example.com")
        @NotBlank(message = "Email is required")
        @Email
        @Size(max = 100)
        String email,

        @Schema(description = "Mã loại khách hàng (xem GET /customer-types)", example = "INDIVIDUAL")
        @NotBlank(message = "Customer type code is required")
        @Size(max = 20)
        String customerTypeCode,

        @Schema(description = "Địa chỉ chi tiết", example = "1 Trang Tien, Hoan Kiem")
        @Size(max = 255)
        String address,

        @Schema(description = "Mã tỉnh/thành (xem GET /provinces)", example = "79")
        @NotBlank(message = "Province code is required")
        @Pattern(regexp = "^\\d{2}$", message = "Province code must be 2 digits")
        String provinceCode) {
}
