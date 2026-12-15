package com.site.corebanking.report.services.impl;

import java.time.LocalDate;
import java.util.List;

import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.stereotype.Service;

import com.site.corebanking.core.services.ExportExcelService;
import com.site.corebanking.core.services.ExportPdfService;
import com.site.corebanking.core.utils.ExportTable;
import com.site.corebanking.report.dto.responses.SummaryFinancialReportResponse;
import com.site.corebanking.report.enums.ReportFormatEnum;
import com.site.corebanking.report.services.ExportFinancialReportService;
import com.site.corebanking.report.services.SummaryFinancialReportService;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class ExportFinancialReportServiceImpl implements ExportFinancialReportService {
    private final SummaryFinancialReportService summaryFinancialReportService;
    private final ExportExcelService exportExcelService;
    private final ExportPdfService exportPdfService;

    @Override
    @ConcurrencyLimit(limitString = "${app.report.max-concurrent-exports}")
    public byte[] execute(LocalDate from, LocalDate to, ReportFormatEnum format) {
        SummaryFinancialReportResponse report = summaryFinancialReportService.execute(from, to);

        ExportTable summary = new ExportTable("Tổng quan",
                List.of("Từ ngày", "Đến ngày", "Tổng phí đã thu"),
                List.of(List.of(report.fromDate(), report.toDate(), report.totalFee())));

        ExportTable balances = new ExportTable("Số dư theo hạng",
                List.of("Hạng tài khoản", "Số tài khoản", "Tổng số dư"),
                report.balances().stream()
                        .map(row -> List.<Object>of(row.tier(), row.accountCount(), row.totalBalance()))
                        .toList());

        ExportTable trends = new ExportTable("Xu hướng giao dịch",
                List.of("Ngày", "Số giao dịch", "Tổng tiền"),
                report.trends().stream()
                        .map(row -> List.<Object>of(row.transactionDate(), row.transactionCount(), row.totalAmount()))
                        .toList());

        List<ExportTable> tables = List.of(summary, balances, trends);

        return switch (format) {
            case EXCEL -> exportExcelService.export(tables);
            case PDF -> exportPdfService.export("BÁO CÁO TÀI CHÍNH", tables);
        };
    }
}
