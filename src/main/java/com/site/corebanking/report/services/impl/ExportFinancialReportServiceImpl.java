package com.site.corebanking.report.services.impl;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;

import com.site.corebanking.core.services.ExportExcelService;
import com.site.corebanking.core.services.ExportExcelService.ExcelSheet;
import com.site.corebanking.report.dto.responses.SummaryFinancialReportResponse;
import com.site.corebanking.report.services.ExportFinancialReportService;
import com.site.corebanking.report.services.SummaryFinancialReportService;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class ExportFinancialReportServiceImpl implements ExportFinancialReportService {
    private final SummaryFinancialReportService summaryFinancialReportService;
    private final ExportExcelService exportExcelService;

    @Override
    public byte[] exportExcel(LocalDate from, LocalDate to) {
        SummaryFinancialReportResponse report = summaryFinancialReportService.execute(from, to);

        ExcelSheet summary = new ExcelSheet("Tổng quan",
                List.of("Từ ngày", "Đến ngày", "Tổng phí đã thu"),
                List.of(List.of(report.fromDate(), report.toDate(), report.totalFee())));

        ExcelSheet balances = new ExcelSheet("Số dư theo hạng",
                List.of("Hạng tài khoản", "Số tài khoản", "Tổng số dư"),
                report.balances().stream()
                        .map(row -> List.<Object>of(row.tier(), row.accountCount(), row.totalBalance()))
                        .toList());

        ExcelSheet trends = new ExcelSheet("Xu hướng giao dịch",
                List.of("Ngày", "Số giao dịch", "Tổng tiền"),
                report.trends().stream()
                        .map(row -> List.<Object>of(row.transactionDate(), row.transactionCount(), row.totalAmount()))
                        .toList());

        return exportExcelService.export(List.of(summary, balances, trends));
    }
}
