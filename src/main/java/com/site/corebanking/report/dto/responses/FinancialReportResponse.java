package com.site.corebanking.report.dto.responses;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.site.corebanking.core.enums.AccountTierEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.report.enums.ReportIntervalEnum;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Báo cáo tài chính của kỳ [fromDate, toDate]: số dư đầu / cuối kỳ, giao dịch và phí đã thu trong kỳ,
 * xu hướng giao dịch theo ngày / tuần / tháng. Mọi số tiền tính bằng VND.
 */
public record FinancialReportResponse(
        @Schema(example = "2026-01-01")
        LocalDate fromDate,
        @Schema(example = "2026-12-31")
        LocalDate toDate,
        @Schema(example = "MONTH")
        ReportIntervalEnum groupBy,
        LocalDateTime generatedAt,
        BalanceSummary balance,
        TransactionSummary transactions,
        @Schema(description = "Đủ mọi chu kỳ trong kỳ báo cáo theo thứ tự thời gian (chu kỳ không có giao dịch: 0)")
        List<TrendPoint> trend) {

    /**
     * Số dư toàn hệ thống. Số dư cuối kỳ của từng tài khoản = số dư hiện tại trừ các giao dịch sau kỳ;
     * số dư đầu kỳ = số dư cuối kỳ trừ dòng tiền ròng trong kỳ.
     */
    public record BalanceSummary(
            @Schema(description = "Tổng số dư đầu ngày fromDate", example = "1500000000.00")
            BigDecimal openingBalance,
            @Schema(description = "Tổng số dư cuối ngày toDate", example = "1750000000.00")
            BigDecimal closingBalance,
            @Schema(description = "closingBalance - openingBalance", example = "250000000.00")
            BigDecimal netChange,
            @Schema(description = "Số tài khoản đang mở cuối kỳ", example = "120")
            long accountCount,
            @Schema(description = "Phân bố số dư cuối kỳ theo hạng, đủ mọi hạng theo thứ tự số dư tăng dần")
            List<TierBalance> tiers) {
    }

    public record TierBalance(
            @Schema(example = "MEDIUM")
            AccountTierEnum tier,
            @Schema(description = "Mốc số dư dưới (bao gồm)", example = "10000000")
            BigDecimal minBalance,
            @Schema(description = "Mốc số dư trên (không bao gồm); null với hạng cao nhất", example = "100000000")
            BigDecimal maxBalance,
            @Schema(example = "40")
            long accountCount,
            @Schema(description = "Tổng số dư cuối kỳ của các tài khoản trong hạng", example = "1200000000.00")
            BigDecimal totalBalance) {

        public static TierBalance of(AccountTierEnum tier, long accountCount, BigDecimal totalBalance) {
            return new TierBalance(tier, tier.getMinBalance(), tier.getMaxBalance(), accountCount, totalBalance);
        }
    }

    /** Giao dịch trong kỳ. Chuyển khoản nội bộ có 2 bút toán: TRANSFER_OUT (tiền ra) và TRANSFER_IN (tiền vào). */
    public record TransactionSummary(
            @Schema(example = "4500")
            long transactionCount,
            @Schema(description = "Tổng tiền vào: DEPOSIT + TRANSFER_IN", example = "900000000.00")
            BigDecimal totalInflow,
            @Schema(description = "Tổng tiền ra: WITHDRAW + TRANSFER_OUT + MAINTENANCE_FEE (chưa gồm phí giao dịch)", example = "640000000.00")
            BigDecimal totalOutflow,
            @Schema(description = "Tổng phí giao dịch đã thu trong kỳ", example = "520000.00")
            BigDecimal totalFee,
            @Schema(description = "Đủ mọi loại giao dịch")
            List<TypeSummary> byType) {
    }

    public record TypeSummary(
            @Schema(example = "WITHDRAW")
            TransactionTypeEnum transactionType,
            @Schema(example = "800")
            long transactionCount,
            @Schema(example = "320000000.00")
            BigDecimal totalAmount,
            @Schema(description = "Phí đã thu", example = "320000.00")
            BigDecimal totalFee) {
    }

    /** 1 chu kỳ của xu hướng; chu kỳ đầu / cuối bị cắt theo kỳ báo cáo. */
    public record TrendPoint(
            @Schema(example = "2026-03-01")
            LocalDate periodStart,
            @Schema(example = "2026-03-31")
            LocalDate periodEnd,
            @Schema(example = "380")
            long transactionCount,
            @Schema(example = "75000000.00")
            BigDecimal inflow,
            @Schema(example = "52000000.00")
            BigDecimal outflow,
            @Schema(description = "Phí đã thu", example = "43000.00")
            BigDecimal totalFee,
            @Schema(description = "inflow - outflow - totalFee: biến động tổng số dư trong chu kỳ", example = "22957000.00")
            BigDecimal netFlow) {
    }
}
