package com.site.corebanking.report.exporters;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import com.site.corebanking.core.enums.AccountTierEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.report.dto.responses.FinancialReportResponse;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.BalanceSummary;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TierBalance;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TransactionSummary;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TrendPoint;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TypeSummary;
import com.site.corebanking.report.enums.ReportFormatEnum;
import com.site.corebanking.report.enums.ReportIntervalEnum;

class FinancialReportExporterTest {

    private static final FinancialReportResponse REPORT = sampleReport();

    @Test
    void excel_writes_summary_and_trend_sheets_with_numeric_cells() throws IOException {
        ExcelFinancialReportExporter exporter = new ExcelFinancialReportExporter();
        assertThat(exporter.format()).isEqualTo(ReportFormatEnum.EXCEL);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(exporter.export(REPORT)))) {
            assertThat(workbook.getNumberOfSheets()).isEqualTo(2);

            Sheet summary = workbook.getSheet("Tổng quan");
            assertThat(summary.getRow(0).getCell(0).getStringCellValue()).isEqualTo("BÁO CÁO TÀI CHÍNH");
            assertThat(valueAfter(summary, "Kỳ báo cáo").getStringCellValue()).isEqualTo("04/03/2026 - 24/03/2026");
            assertThat(valueAfter(summary, "Số dư đầu kỳ").getNumericCellValue()).isEqualTo(149_005_000.0);
            assertThat(valueAfter(summary, "Số dư cuối kỳ").getNumericCellValue()).isEqualTo(152_502_500.0);
            assertThat(valueAfter(summary, "Tổng phí giao dịch đã thu").getNumericCellValue()).isEqualTo(2_500.0);
            Row withdraw = rowStartingWith(summary, "Rút tiền");
            assertThat(withdraw.getCell(1).getNumericCellValue()).isEqualTo(2.0);
            assertThat(withdraw.getCell(3).getNumericCellValue()).isEqualTo(1_500.0);
            assertThat(rowStartingWith(summary, "Trung bình").getCell(1).getStringCellValue())
                    .isEqualTo("10.000.000 - dưới 100.000.000");

            // Dòng tiêu đề cột, 1 dòng / chu kỳ, dòng tổng cộng
            Sheet trend = workbook.getSheet("Xu hướng giao dịch");
            assertThat(trend.getLastRowNum()).isEqualTo(REPORT.trend().size() + 1);
            Row firstWeek = trend.getRow(1);
            assertThat(firstWeek.getCell(0).getLocalDateTimeCellValue().toLocalDate()).isEqualTo("2026-03-04");
            assertThat(firstWeek.getCell(1).getLocalDateTimeCellValue().toLocalDate()).isEqualTo("2026-03-08");
            assertThat(firstWeek.getCell(6).getNumericCellValue()).isEqualTo(3_999_000.0);
            Row total = trend.getRow(trend.getLastRowNum());
            assertThat(total.getCell(0).getStringCellValue()).isEqualTo("Tổng cộng");
            assertThat(total.getCell(2).getNumericCellValue()).isEqualTo(6.0);
            assertThat(total.getCell(6).getNumericCellValue()).isEqualTo(3_497_500.0);
        }
    }

    @Test
    void pdf_renders_vietnamese_text_and_formatted_amounts() throws IOException {
        PdfFinancialReportExporter exporter = new PdfFinancialReportExporter();
        assertThat(exporter.format()).isEqualTo(ReportFormatEnum.PDF);

        byte[] pdf = exporter.export(REPORT);

        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        PdfReader reader = new PdfReader(pdf);
        try {
            String text = new PdfTextExtractor(reader).getTextFromPage(1);
            // Chữ có dấu chỉ ra đúng khi font nhúng có đủ glyph tiếng Việt
            assertThat(text).contains("BÁO CÁO TÀI CHÍNH", "Số dư đầu kỳ", "Tổng phí giao dịch đã thu",
                    "Chuyển khoản đi", "Xu hướng giao dịch", "149.005.000,00", "2.500,00", "04/03/2026");
        } finally {
            reader.close();
        }
    }

    @Test
    void pdf_table_of_a_long_daily_trend_spans_several_pages() throws IOException {
        List<TrendPoint> days = IntStream.range(0, 366)
                .mapToObj(i -> LocalDate.of(2028, 1, 1).plusDays(i))
                .map(day -> new TrendPoint(day, day, 1, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.TEN))
                .toList();
        FinancialReportResponse yearly = new FinancialReportResponse(LocalDate.of(2028, 1, 1),
                LocalDate.of(2028, 12, 31), ReportIntervalEnum.DAY, REPORT.generatedAt(), REPORT.balance(),
                REPORT.transactions(), days);

        PdfReader reader = new PdfReader(new PdfFinancialReportExporter().export(yearly));
        try {
            assertThat(reader.getNumberOfPages()).isGreaterThan(1);
            String lastPage = new PdfTextExtractor(reader).getTextFromPage(reader.getNumberOfPages());
            assertThat(lastPage).contains("Từ ngày", "31/12/2028"); // tiêu đề cột lặp lại ở trang sau
        } finally {
            reader.close();
        }
    }

    private static Cell valueAfter(Sheet sheet, String label) {
        return rowStartingWith(sheet, label).getCell(1);
    }

    private static Row rowStartingWith(Sheet sheet, String label) {
        for (Row row : sheet) {
            if (row.getCell(0) != null && label.equals(row.getCell(0).getStringCellValue())) {
                return row;
            }
        }
        throw new AssertionError("No row starts with " + label);
    }

    // Cùng số liệu với FinancialReportServiceTest: kỳ 04/03 - 24/03/2026 theo tuần
    private static FinancialReportResponse sampleReport() {
        BalanceSummary balance = new BalanceSummary(new BigDecimal("149005000"), new BigDecimal("152502500"),
                new BigDecimal("3497500"), 4, List.of(
                        TierBalance.of(AccountTierEnum.LOW, 3, new BigDecimal("2502500")),
                        TierBalance.of(AccountTierEnum.MEDIUM, 0, BigDecimal.ZERO),
                        TierBalance.of(AccountTierEnum.HIGH, 1, new BigDecimal("150000000"))));
        TransactionSummary transactions = new TransactionSummary(6, new BigDecimal("7000000"),
                new BigDecimal("3500000"), new BigDecimal("2500"), List.of(
                        new TypeSummary(TransactionTypeEnum.DEPOSIT, 2, new BigDecimal("5000000"), BigDecimal.ZERO),
                        new TypeSummary(TransactionTypeEnum.WITHDRAW, 2, new BigDecimal("1500000"),
                                new BigDecimal("1500")),
                        new TypeSummary(TransactionTypeEnum.TRANSFER_IN, 1, new BigDecimal("2000000"),
                                BigDecimal.ZERO),
                        new TypeSummary(TransactionTypeEnum.TRANSFER_OUT, 1, new BigDecimal("2000000"),
                                new BigDecimal("1000"))));
        List<TrendPoint> trend = List.of(
                point("2026-03-04", "2026-03-08", 3, "5000000", "1000000", "1000"),
                point("2026-03-09", "2026-03-15", 0, "0", "0", "0"),
                point("2026-03-16", "2026-03-22", 2, "2000000", "2000000", "1000"),
                point("2026-03-23", "2026-03-24", 1, "0", "500000", "500"));
        return new FinancialReportResponse(LocalDate.of(2026, 3, 4), LocalDate.of(2026, 3, 24),
                ReportIntervalEnum.WEEK, LocalDateTime.of(2026, 3, 25, 8, 30), balance, transactions, trend);
    }

    private static TrendPoint point(String start, String end, long count, String inflow, String outflow,
            String fee) {
        BigDecimal in = new BigDecimal(inflow);
        BigDecimal out = new BigDecimal(outflow);
        BigDecimal fees = new BigDecimal(fee);
        return new TrendPoint(LocalDate.parse(start), LocalDate.parse(end), count, in, out, fees,
                in.subtract(out).subtract(fees));
    }
}
