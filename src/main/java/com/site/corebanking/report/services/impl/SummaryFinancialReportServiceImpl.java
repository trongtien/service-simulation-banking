package com.site.corebanking.report.services.impl;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.core.repositories.SummaryTransactionByAnnualRepository;
import com.site.corebanking.core.repositories.SummaryTransactionTrendRepository;
import com.site.corebanking.core.services.DateRangeBuilder;
import com.site.corebanking.core.services.DateRangeBuilder.DateRange;
import com.site.corebanking.core.utils.RangeValidator;
import com.site.corebanking.report.constants.MessageErrorReport;
import com.site.corebanking.report.dto.responses.SummaryFinancialReportResponse;
import com.site.corebanking.report.dto.responses.SummaryTransactionTrendResponse;
import com.site.corebanking.report.services.SummaryFinancialReportService;
import com.site.corebanking.report.services.TotalAccountTransactionByTierService;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class SummaryFinancialReportServiceImpl implements SummaryFinancialReportService {
    private final TotalAccountTransactionByTierService balanceService;
    private final SummaryTransactionTrendRepository trendRepository;
    private final SummaryTransactionByAnnualRepository annualRepository;

    @Override
    @Transactional(readOnly = true)
    public SummaryFinancialReportResponse execute(LocalDate from, LocalDate to) {
        RangeValidator.requireOrdered(from, to, MessageErrorReport.INVALID_DATE_RANGE);
        DateRange range = DateRangeBuilder.ofWithDateRange(from, to);

        List<SummaryTransactionTrendResponse> trends = trendRepository.get(range.fromDate(), range.toDate()).stream()
                .map(view -> new SummaryTransactionTrendResponse(view.getTransactionDate(),
                        view.getTransactionCount(), view.getTotalAmount()))
                .toList();

        return new SummaryFinancialReportResponse(from, to, balanceService.execute(), trends,
                annualRepository.execute(range.fromDate(), range.toDate(), List.of()).getTotalFee());
    }
}
