package com.site.corebanking.account.dto.requests;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

public record CreateCustomerRequest(
        @Schema(example = "Nguyen Van A")
        @NotBlank(message = "Full name is required")
        @Size(max = 100)
        String fullName,

        @Schema(description = "Số Căn cước công dân (12 chữ số), không sửa được sau khi tạo", example = "079203001234")
        @NotBlank(message = "CCCD is required")
        @Pattern(regexp = "^\\d{12}$", message = "CCCD must be 12 digits")
        String cccd,

        @Schema(example = "0912345678")
        @NotBlank(message = "Phone is required")
        @Pattern(regexp = "^0[35789]\\d{8}$", message = "Phone must be a valid Vietnamese mobile number")
        String phone,

        @Schema(example = "a@example.com")
        @NotBlank(message = "Email is required")
        @Email
        @Size(max = 100)
        String email,

        @Schema(description = "Mã loại khách hàng (xem GET /customer-types)", example = "INDIVIDUAL")
        @NotBlank(message = "Customer type code is required")
        @Size(max = 20)
        String customerTypeCode,

        @Schema(description = "Địa chỉ chi tiết", example = "123 Nguyen Hue, Ben Nghe, Quan 1")
        @Size(max = 255)
        String address,

        @Schema(description = "Code province", example = "79")
        @NotBlank(message = "Province code is required")
        @Pattern(regexp = "^\\d{2}$", message = "Province code must be 2 digits")
        String provinceCode) {
}
