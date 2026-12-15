package com.site.corebanking.report.dto.responses;

import java.math.BigDecimal;

import com.site.corebanking.core.enums.AccountTierEnum;

public record TotalAccountTransactionByTierResponse(
        AccountTierEnum tier,
        long accountCount,
        BigDecimal totalBalance,
        long transactionCount) {
}
