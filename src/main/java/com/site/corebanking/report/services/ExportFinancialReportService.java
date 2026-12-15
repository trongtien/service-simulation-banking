package com.site.corebanking.report.services;

import java.time.LocalDate;

public interface ExportFinancialReportService {
    byte[] exportExcel(LocalDate from, LocalDate to);
}
