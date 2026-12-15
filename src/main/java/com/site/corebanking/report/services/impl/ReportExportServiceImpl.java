package com.site.corebanking.report.services.impl;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.site.corebanking.report.dto.query.FinancialReportQuery;
import com.site.corebanking.report.dto.responses.FinancialReportResponse;
import com.site.corebanking.report.dto.responses.ReportFile;
import com.site.corebanking.report.enums.ReportFormatEnum;
import com.site.corebanking.report.exporters.FinancialReportExporter;
import com.site.corebanking.report.services.FinancialReportService;
import com.site.corebanking.report.services.ReportExportService;

/**
 * Tách khỏi FinancialReportService: số liệu đọc trong 1 DB transaction ngắn,
 * còn việc ghi file (chậm hơn) chạy
 * sau khi transaction đã đóng, không giữ connection trong lúc ghi.
 */
@Service
public class ReportExportServiceImpl implements ReportExportService {

    private final FinancialReportService financialReportService;
    private final Map<ReportFormatEnum, FinancialReportExporter> exporters;

    public ReportExportServiceImpl(FinancialReportService financialReportService,
            List<FinancialReportExporter> exporters) {
        this.financialReportService = financialReportService;
        this.exporters = exporters.stream().collect(Collectors.toMap(FinancialReportExporter::format,
                Function.identity(), (first, second) -> {
                    throw new IllegalStateException("Two exporters for format " + first.format());
                }, () -> new EnumMap<>(ReportFormatEnum.class)));
    }

    @Override
    public ReportFile exportFinancialReport(FinancialReportQuery request, ReportFormatEnum format) {
        FinancialReportExporter exporter = exporters.get(format);
        if (exporter == null) {
            throw new IllegalStateException("No exporter for format " + format);
        }

        FinancialReportResponse report = financialReportService.generate(request);
        String fileName = "financial-report_%s_%s.%s".formatted(report.fromDate(), report.toDate(),
                format.getExtension());
        return new ReportFile(fileName, format.getContentType(), exporter.export(report));
    }
}
