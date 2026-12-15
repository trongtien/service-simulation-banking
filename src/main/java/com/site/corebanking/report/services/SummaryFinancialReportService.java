package com.site.corebanking.report.services;

import java.time.LocalDate;

import com.site.corebanking.report.dto.responses.SummaryFinancialReportResponse;

public interface SummaryFinancialReportService {
    SummaryFinancialReportResponse execute(LocalDate from, LocalDate to);
}
