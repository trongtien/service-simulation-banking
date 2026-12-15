package com.site.corebanking.report.dto.responses;

import java.math.BigDecimal;

public interface SummaryTransactionByAnnualResponse {
    long getTransactionCount();

    BigDecimal getTotalAmount();

    BigDecimal getMaxAmount();

    BigDecimal getMinAmount();

    BigDecimal getAverageAmount();

    BigDecimal getTotalFee();

    BigDecimal getTotalBalance();
}
