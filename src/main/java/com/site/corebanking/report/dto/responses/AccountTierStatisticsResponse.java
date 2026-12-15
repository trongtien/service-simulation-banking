package com.site.corebanking.report.dto.responses;

import java.math.BigDecimal;
import java.util.List;

import com.site.corebanking.core.enums.AccountTierEnum;

import io.swagger.v3.oas.annotations.media.Schema;

/** Thống kê tài khoản chưa đóng (ACTIVE, LOCKED) và giao dịch của chúng theo hạng số dư. */
public record AccountTierStatisticsResponse(
        @Schema(description = "Đủ mọi hạng, theo thứ tự số dư tăng dần (hạng không có tài khoản: số lượng 0)")
        List<TierStatistics> tiers,
        @Schema(description = "Tổng số tài khoản chưa đóng", example = "120")
        long totalAccounts,
        @Schema(description = "Tổng số giao dịch của các tài khoản đó", example = "4500")
        long totalTransactions) {

    public static AccountTierStatisticsResponse of(List<TierStatistics> tiers) {
        return new AccountTierStatisticsResponse(tiers,
                tiers.stream().mapToLong(TierStatistics::accountCount).sum(),
                tiers.stream().mapToLong(TierStatistics::transactionCount).sum());
    }

    public record TierStatistics(
            @Schema(example = "MEDIUM")
            AccountTierEnum tier,
            @Schema(description = "Mốc số dư dưới (bao gồm), VND", example = "10000000")
            BigDecimal minBalance,
            @Schema(description = "Mốc số dư trên (không bao gồm), VND; null với hạng cao nhất", example = "100000000")
            BigDecimal maxBalance,
            @Schema(description = "Số tài khoản trong hạng", example = "40")
            long accountCount,
            @Schema(description = "Số giao dịch của các tài khoản trong hạng", example = "1500")
            long transactionCount) {

        public static TierStatistics of(AccountTierEnum tier, long accountCount, long transactionCount) {
            return new TierStatistics(tier, tier.getMinBalance(), tier.getMaxBalance(), accountCount,
                    transactionCount);
        }
    }
}
