package com.site.corebanking.payment.dto.requests;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/** Nạp tiền / rút tiền trên 1 tài khoản. */
public record CashTransactionRequest(
        @Schema(example = "1")
        @NotNull(message = "Account ID is required")
        @Positive
        Long accountId,

        @Schema(example = "1000000")
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        @Digits(integer = 17, fraction = 2)
        BigDecimal amount,

        @Schema(description = "Địa điểm thực hiện giao dịch", example = "ATM 12 Nguyen Hue, Q1, TP.HCM")
        @NotBlank(message = "Location is required")
        @Size(max = 255)
        String location) {
}
