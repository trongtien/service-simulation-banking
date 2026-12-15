package com.site.corebanking.account.dto.requests;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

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
        AccountStatusEnum accountStatus,

        @Schema(description = "Lý do đổi trạng thái, bắt buộc khi accountStatus khác trạng thái hiện tại", example = "Nghi ngờ gian lận")
        @Size(max = 255, message = "Reason must be at most 255 characters")
        String statusReason) {
}
