package com.site.corebanking.account.dto.requests;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import com.site.corebanking.core.enums.AccountStatusEnum;

import io.swagger.v3.oas.annotations.media.Schema;

public record UpdateAccountRequest(
        @Schema(description = "Số tiền tối đa cho mỗi lần rút / chuyển khoản", example = "100000000")
        @NotNull(message = "Transaction limit is required")
        @DecimalMin(value = "0.01", message = "Transaction limit must be greater than 0")
        @Digits(integer = 17, fraction = 2)
        BigDecimal transactionLimit,

        @Schema(description = "CLOSED chỉ khi số dư bằng 0; tài khoản đã CLOSED không sửa được nữa", example = "LOCKED")
        @NotNull(message = "Account status is required")
        AccountStatusEnum accountStatus) {
}
