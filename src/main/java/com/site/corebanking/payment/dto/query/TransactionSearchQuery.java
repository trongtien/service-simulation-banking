package com.site.corebanking.payment.dto.query;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Positive;

import org.springframework.format.annotation.DateTimeFormat;

import com.site.corebanking.core.enums.TransactionTypeEnum;

import io.swagger.v3.oas.annotations.media.Schema;

public record TransactionSearchQuery(
        @Schema(example = "1")
        @Positive
        Long accountId,

        @Schema(example = "WITHDRAW")
        TransactionTypeEnum transactionType,

        @Schema(example = "100000")
        BigDecimal minAmount,

        @Schema(example = "10000000")
        BigDecimal maxAmount,

        @Schema(description = "Time create start", example = "2026-01-01")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate fromDate,

        @Schema(description = "Time create end", example = "2026-12-31")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate toDate

) {
}
