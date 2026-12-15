package com.site.corebanking.payment.dto.requests;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

public record TransferRequest(
        @Schema(description = "Account out transfer", example = "1")
        @NotNull(message = "Source account ID is required")
        @Positive
        Long fromAccountId,

        @Schema(description = "Account in transfer", example = "2")
        @NotNull(message = "Destination account ID is required")
        @Positive
        Long toAccountId,

        @Schema(example = "500000")
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        @Digits(integer = 17, fraction = 2)
        BigDecimal amount,

        @Schema(description = "Location excute transfer", example = "Mobile banking")
        @NotBlank(message = "Location is required")
        @Size(max = 255)
        String location) {
}
