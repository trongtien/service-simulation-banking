package com.site.corebanking.report.exporters;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import com.site.corebanking.report.dto.responses.FinancialReportResponse;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.BalanceSummary;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TierBalance;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TransactionSummary;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TrendPoint;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TypeSummary;
import com.site.corebanking.report.enums.ReportFormatEnum;

/**
 * File .xlsx 2 sheet: "Tổng quan" (số dư, giao dịch và phí theo loại) và "Xu
 * hướng giao dịch" (1 dòng / chu kỳ).
 * Số và ngày ghi thành ô số / ô ngày có định dạng, không phải chuỗi, để người
 * dùng tính tiếp hoặc vẽ biểu đồ.
 * Báo cáo đã gom nhóm nên ít dòng: dùng XSSFWorkbook trong bộ nhớ, không cần
 * SXSSF (streaming).
 */
@Component
public class ExcelFinancialReportExporter implements FinancialReportExporter {

    // Độ rộng cột theo số ký tự. Không dùng autoSizeColumn: hàm đó đo chữ bằng font
    // AWT của hệ điều hành,
    // chậm và dễ lỗi trên server / container không cài font.
    private static final int[] SUMMARY_WIDTHS = { 42, 30, 18, 24 };
    private static final int[] TREND_WIDTHS = { 14, 14, 14, 22, 22, 18, 22 };

    @Override
    public ReportFormatEnum format() {
        return ReportFormatEnum.EXCEL;
    }

    @Override
    public byte[] export(FinancialReportResponse report) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Styles styles = new Styles(workbook);
            writeSummary(new SheetWriter(workbook.createSheet(ReportLabels.SUMMARY_SHEET), styles, SUMMARY_WIDTHS),
                    report);
            writeTrend(new SheetWriter(workbook.createSheet(ReportLabels.TREND_SHEET), styles, TREND_WIDTHS),
                    report);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write Excel report", e);
        }
    }

    private static void writeSummary(SheetWriter sheet, FinancialReportResponse report) {
        sheet.row().title(ReportLabels.TITLE);
        sheet.row().text(ReportLabels.PERIOD).text(ReportLabels.period(report));
        sheet.row().text(ReportLabels.GROUP_BY).text(ReportLabels.interval(report.groupBy()));
        sheet.row().text(ReportLabels.GENERATED_AT).text(ReportLabels.dateTime(report.generatedAt()));
        sheet.row().text(ReportLabels.CURRENCY).text(ReportLabels.CURRENCY_VALUE);

        BalanceSummary balance = report.balance();
        sheet.skipRow();
        sheet.boldRow().text(ReportLabels.BALANCE_SECTION);
        sheet.row().text(ReportLabels.OPENING_BALANCE).money(balance.openingBalance());
        sheet.row().text(ReportLabels.CLOSING_BALANCE).money(balance.closingBalance());
        sheet.row().text(ReportLabels.NET_CHANGE).money(balance.netChange());
        sheet.row().text(ReportLabels.ACCOUNT_COUNT).count(balance.accountCount());
        sheet.skipRow();
        sheet.header(ReportLabels.TIER_HEADERS);
        for (TierBalance tier : balance.tiers()) {
            sheet.row().text(ReportLabels.tier(tier.tier())).text(ReportLabels.tierRange(tier))
                    .count(tier.accountCount()).money(tier.totalBalance());
        }
        sheet.boldRow().text(ReportLabels.TOTAL).skip().count(balance.accountCount()).money(balance.closingBalance());

        TransactionSummary transactions = report.transactions();
        sheet.skipRow();
        sheet.boldRow().text(ReportLabels.TRANSACTION_SECTION);
        sheet.header(ReportLabels.TYPE_HEADERS);
        for (TypeSummary type : transactions.byType()) {
            sheet.row().text(ReportLabels.type(type.transactionType())).count(type.transactionCount())
                    .money(type.totalAmount()).money(type.totalFee());
        }
        // Tổng số tiền của mọi loại không có nghĩa (cộng cả tiền vào lẫn tiền ra) nên
        // để trống
        sheet.boldRow().text(ReportLabels.TOTAL).count(transactions.transactionCount()).skip()
                .money(transactions.totalFee());
        sheet.skipRow();
        sheet.row().text(ReportLabels.TOTAL_INFLOW).money(transactions.totalInflow());
        sheet.row().text(ReportLabels.TOTAL_OUTFLOW).money(transactions.totalOutflow());
        sheet.boldRow().text(ReportLabels.TOTAL_FEE).money(transactions.totalFee());
    }

    private static void writeTrend(SheetWriter sheet, FinancialReportResponse report) {
        sheet.header(ReportLabels.TREND_HEADERS);
        sheet.freezeHeader();
        for (TrendPoint point : report.trend()) {
            sheet.row().date(point.periodStart()).date(point.periodEnd()).count(point.transactionCount())
                    .money(point.inflow()).money(point.outflow()).money(point.totalFee()).money(point.netFlow());
        }
        TransactionSummary total = report.transactions();
        sheet.boldRow().text(ReportLabels.TOTAL).skip().count(total.transactionCount())
                .money(total.totalInflow()).money(total.totalOutflow()).money(total.totalFee())
                .money(report.balance().netChange());
    }

    /** Ghi tuần tự từng dòng của 1 sheet, từ trên xuống. */
    private static final class SheetWriter {
        private final Sheet sheet;
        private final Styles styles;
        private int nextRow;

        SheetWriter(Sheet sheet, Styles styles, int[] columnWidths) {
            this.sheet = sheet;
            this.styles = styles;
            for (int i = 0; i < columnWidths.length; i++) {
                sheet.setColumnWidth(i, columnWidths[i] * 256);
            }
        }

        RowWriter row() {
            return new RowWriter(sheet.createRow(nextRow++), styles, false);
        }

        RowWriter boldRow() {
            return new RowWriter(sheet.createRow(nextRow++), styles, true);
        }

        void header(String... labels) {
            Row row = sheet.createRow(nextRow++);
            for (int i = 0; i < labels.length; i++) {
                Cell cell = row.createCell(i);
                cell.setCellValue(labels[i]);
                cell.setCellStyle(styles.header);
            }
        }

        void skipRow() {
            nextRow++;
        }

        // Giữ dòng tiêu đề cột khi cuộn
        void freezeHeader() {
            sheet.createFreezePane(0, nextRow);
        }
    }

    /** Ghi 1 dòng từ trái sang phải. */
    private static final class RowWriter {
        private final Row row;
        private final Styles styles;
        private final boolean bold;
        private int nextColumn;

        RowWriter(Row row, Styles styles, boolean bold) {
            this.row = row;
            this.styles = styles;
            this.bold = bold;
        }

        RowWriter title(String value) {
            return text(value, styles.title);
        }

        RowWriter text(String value) {
            return text(value, bold ? styles.bold : null);
        }

        RowWriter money(BigDecimal value) {
            // Excel lưu số dạng double (15 chữ số có nghĩa): đủ chính xác cho số tiền có 2
            // chữ số thập phân
            Cell cell = next(bold ? styles.boldMoney : styles.money);
            cell.setCellValue(value.doubleValue());
            return this;
        }

        RowWriter count(long value) {
            Cell cell = next(bold ? styles.boldCount : styles.count);
            cell.setCellValue(value);
            return this;
        }

        RowWriter date(LocalDate value) {
            Cell cell = next(styles.date);
            cell.setCellValue(value);
            return this;
        }

        RowWriter skip() {
            nextColumn++;
            return this;
        }

        private RowWriter text(String value, CellStyle style) {
            Cell cell = next(style);
            cell.setCellValue(value);
            return this;
        }

        private Cell next(CellStyle style) {
            Cell cell = row.createCell(nextColumn++);
            if (style != null) {
                cell.setCellStyle(style);
            }
            return cell;
        }
    }

    /**
     * Style tạo 1 lần cho cả workbook (file .xlsx giới hạn số style, không tạo mới
     * cho từng ô).
     */
    private static final class Styles {
        final CellStyle title;
        final CellStyle bold;
        final CellStyle header;
        final CellStyle money;
        final CellStyle boldMoney;
        final CellStyle count;
        final CellStyle boldCount;
        final CellStyle date;

        Styles(Workbook workbook) {
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);

            title = workbook.createCellStyle();
            title.setFont(titleFont);
            bold = workbook.createCellStyle();
            bold.setFont(boldFont);

            header = workbook.createCellStyle();
            header.setFont(boldFont);
            header.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            header.setBorderBottom(BorderStyle.THIN);

            short moneyFormat = workbook.createDataFormat().getFormat("#,##0.00");
            short countFormat = workbook.createDataFormat().getFormat("#,##0");
            money = numberStyle(workbook, moneyFormat, null);
            boldMoney = numberStyle(workbook, moneyFormat, boldFont);
            count = numberStyle(workbook, countFormat, null);
            boldCount = numberStyle(workbook, countFormat, boldFont);
            date = numberStyle(workbook, workbook.createDataFormat().getFormat("dd/mm/yyyy"), null);
        }

        private static CellStyle numberStyle(Workbook workbook, short format, Font font) {
            CellStyle style = workbook.createCellStyle();
            style.setDataFormat(format);
            if (font != null) {
                style.setFont(font);
            }
            return style;
        }
    }
}
