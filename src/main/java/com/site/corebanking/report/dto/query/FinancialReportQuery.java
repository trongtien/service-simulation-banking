package com.site.corebanking.report.dto.query;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

import org.springframework.format.annotation.DateTimeFormat;

import com.site.corebanking.report.enums.ReportIntervalEnum;

import io.swagger.v3.oas.annotations.media.Schema;

/** Kỳ báo cáo [fromDate, toDate], tính trọn ngày ở cả 2 đầu. */
public record FinancialReportQuery(
        @Schema(description = "Period start", example = "2026-01-01")
        @NotNull(message = "From date is required")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate fromDate,

        @Schema(description = "Period end (whole day included), period at most " + MAX_PERIOD_DAYS + " days", example = "2026-12-31")
        @NotNull(message = "To date is required")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate toDate,

        @Schema(description = "Length of each trend point, default DAY", example = "MONTH")
        ReportIntervalEnum groupBy

) {

    /** Giới hạn độ dài kỳ: báo cáo chạy đồng bộ, quét giao dịch của cả kỳ. */
    public static final int MAX_PERIOD_DAYS = 366;

    public ReportIntervalEnum groupByOrDefault() {
        return groupBy == null ? ReportIntervalEnum.DAY : groupBy;
    }
}
