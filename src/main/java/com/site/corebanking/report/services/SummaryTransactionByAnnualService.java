package com.site.corebanking.report.services;

import java.time.LocalDate;
import java.util.List;

import com.site.corebanking.core.enums.ReportTimeAnnualTypeEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.report.dto.responses.SummaryTransactionByAnnualResponse;

public interface SummaryTransactionByAnnualService {
    SummaryTransactionByAnnualResponse execute(LocalDate from, LocalDate to,
            ReportTimeAnnualTypeEnum reportTimeAnnualType, List<TransactionTypeEnum> transactionTypes);
}
