package com.site.corebanking.report.services;

import java.time.LocalDate;

import com.site.corebanking.report.enums.ReportFormatEnum;

public interface ExportFinancialReportService {
    byte[] execute(LocalDate from, LocalDate to, ReportFormatEnum format);
}
