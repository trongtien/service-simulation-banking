package com.site.corebanking.report.services;

import com.site.corebanking.report.dto.query.FinancialReportQuery;
import com.site.corebanking.report.dto.responses.ReportFile;
import com.site.corebanking.report.enums.ReportFormatEnum;

public interface ReportExportService {
    /** Lập báo cáo tài chính của kỳ rồi xuất ra file theo định dạng yêu cầu. */
    ReportFile exportFinancialReport(FinancialReportQuery request, ReportFormatEnum format);
}
