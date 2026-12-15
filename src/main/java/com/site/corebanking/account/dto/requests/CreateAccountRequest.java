package com.site.corebanking.account.dto.requests;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Tài khoản mở với số dư 0 và trạng thái ACTIVE; nạp tiền qua POST
 * /transactions/deposit.
 */
public record CreateAccountRequest(
        @Schema(description = "Mã khách hàng sở hữu tài khoản", example = "791234567890")
        @NotBlank(message = "Customer number is required")
        @Pattern(regexp = "^\\d{12}$", message = "Customer number must be 12 digits")
        String cusNo,

        @Schema(description = "Số tiền tối đa cho mỗi lần rút / chuyển khoản", example = "50000000")
        @NotNull(message = "Transaction limit is required")
        @DecimalMin(value = "0.01", message = "Transaction limit must be greater than 0")
        @Digits(integer = 17, fraction = 2)
        BigDecimal transactionLimit) {
}
