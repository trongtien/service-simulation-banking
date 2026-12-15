package com.site.corebanking.report.dto.responses;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SummaryTransactionTrendResponse(
        LocalDate transactionDate,
        long transactionCount,
        BigDecimal totalAmount) {
}
