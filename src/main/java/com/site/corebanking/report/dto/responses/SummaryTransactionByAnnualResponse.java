package com.site.corebanking.report.dto.responses;

import java.math.BigDecimal;

public record SummaryTransactionByAnnualResponse(
        long transactionCount,
        BigDecimal totalAmount,
        BigDecimal maxAmount,
        BigDecimal minAmount,
        BigDecimal averageAmount,
        BigDecimal totalFee) {
}
