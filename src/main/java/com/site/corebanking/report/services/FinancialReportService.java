package com.site.corebanking.report.services;

import com.site.corebanking.report.dto.query.FinancialReportQuery;
import com.site.corebanking.report.dto.responses.FinancialReportResponse;

public interface FinancialReportService {
    /** Số liệu báo cáo tài chính của kỳ: số dư, giao dịch và phí đã thu, xu hướng giao dịch. */
    FinancialReportResponse generate(FinancialReportQuery request);
}
