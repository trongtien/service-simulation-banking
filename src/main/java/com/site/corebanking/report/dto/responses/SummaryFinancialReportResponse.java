package com.site.corebanking.report.dto.responses;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SummaryFinancialReportResponse(
        LocalDate fromDate,
        LocalDate toDate,
        List<TotalAccountTransactionByTierResponse> balances,
        List<SummaryTransactionTrendResponse> trends,
        BigDecimal totalFee

) {
}
