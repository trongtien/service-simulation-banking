package com.site.corebanking.account.dto.query;

import java.time.LocalDate;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;

import com.site.corebanking.core.enums.RegionEnum;

import io.swagger.v3.oas.annotations.media.Schema;

public record CustomerSearchQuery(
        @Schema(description = "Search in fullname, email, phone", example = "nguyen")
        @Size(max = 100)
        String keyword,

        @Schema(description = "Search customer number", example = "791234567890")
        @Pattern(regexp = "^\\d{12}$", message = "Customer number must be 12 digits")
        String cusNo,

        @Schema(description = "Search CCCD", example = "079203001234")
        @Pattern(regexp = "^\\d{12}$", message = "CCCD must be 12 digits")
        String cccd,

        @Schema(example = "79")
        @Pattern(regexp = "^\\d{2}$", message = "Province code must be 2 digits")
        String provinceCode,

        @Schema(example = "SOUTH")
        RegionEnum region,

        @Schema(example = "2026-01-01", description = "Time created start")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate createdFrom,

        @Schema(example = "2026-12-31", description = "Time created end")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate createdTo

) {
}
