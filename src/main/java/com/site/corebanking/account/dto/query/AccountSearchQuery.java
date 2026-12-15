package com.site.corebanking.account.dto.query;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Pattern;

import org.springframework.format.annotation.DateTimeFormat;

import com.site.corebanking.core.enums.AccountStatusEnum;

import io.swagger.v3.oas.annotations.media.Schema;

public record AccountSearchQuery(
        @Schema(description = "Search customer number", example = "791234567890")
        @Pattern(regexp = "^\\d{12}$", message = "Customer number must be 12 digits")
        String cusNo,

        @Schema(example = "ACTIVE")
        AccountStatusEnum accountStatus,

        @Schema(example = "0")
        BigDecimal minBalance,

        @Schema(example = "100000000")
        BigDecimal maxBalance,

        @Schema(description = "Time create account start", example = "2026-01-01")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate createdFrom,

        @Schema(description = "Time create account end", example = "2026-12-31")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate createdTo

) {
}
