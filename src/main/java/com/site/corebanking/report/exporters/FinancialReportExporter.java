package com.site.corebanking.report.exporters;

import com.site.corebanking.report.dto.responses.FinancialReportResponse;
import com.site.corebanking.report.enums.ReportFormatEnum;

/**
 * Ghi báo cáo tài chính ra 1 định dạng file. Mỗi định dạng là 1 bean; thêm định
 * dạng mới (CSV...) chỉ cần thêm
 * 1 implementation, ReportExportService tự nhận qua {@link #format()}.
 */
public interface FinancialReportExporter {
    ReportFormatEnum format();

    byte[] export(FinancialReportResponse report);
}
