package com.site.corebanking.report.exporters;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.HeaderFooter;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.GrayColor;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import com.site.corebanking.report.dto.responses.FinancialReportResponse;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.BalanceSummary;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TierBalance;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TransactionSummary;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TrendPoint;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TypeSummary;
import com.site.corebanking.report.enums.ReportFormatEnum;

/**
 * File PDF khổ A4, cùng nội dung với file Excel: số dư, giao dịch và phí theo
 * loại, xu hướng giao dịch.
 */
@Component
public class PdfFinancialReportExporter implements FinancialReportExporter {

    // Font chuẩn của PDF (Helvetica...) chỉ có bảng mã Latin-1, không hiện được chữ
    // tiếng Việt có dấu.
    // Nhúng font TrueType Liberation Sans (gói openpdf-fonts-extra) với bảng mã
    // Unicode Identity-H;
    // PDF chỉ chứa các ký tự thực sự dùng (subset), không chứa cả font.
    private static final String REGULAR_FONT = "liberation/LiberationSans-Regular.ttf";
    private static final String BOLD_FONT = "liberation/LiberationSans-Bold.ttf";
    private static final GrayColor HEADER_BACKGROUND = new GrayColor(0.88f);
    private static final float CELL_PADDING = 3;

    private final Font titleFont;
    private final Font sectionFont;
    private final Font normalFont;
    private final Font boldFont;

    public PdfFinancialReportExporter() {
        BaseFont regular = loadFont(REGULAR_FONT);
        BaseFont bold = loadFont(BOLD_FONT);
        this.titleFont = new Font(bold, 16);
        this.sectionFont = new Font(bold, 12);
        this.normalFont = new Font(regular, 9);
        this.boldFont = new Font(bold, 9);
    }

    @Override
    public ReportFormatEnum format() {
        return ReportFormatEnum.PDF;
    }

    @Override
    public byte[] export(FinancialReportResponse report) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.addTitle(ReportLabels.TITLE + " " + ReportLabels.period(report));
        document.setFooter(pageNumberFooter());
        document.open();
        try {
            writeHeader(document, report);
            writeBalance(document, report.balance());
            writeTransactions(document, report.transactions());
            writeTrend(document, report);
        } finally {
            document.close();
        }
        return out.toByteArray();
    }

    private void writeHeader(Document document, FinancialReportResponse report) {
        Paragraph title = new Paragraph(ReportLabels.TITLE, titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(6);
        document.add(title);

        String info = ReportLabels.PERIOD + ": " + ReportLabels.period(report)
                + "    " + ReportLabels.GROUP_BY + ": " + ReportLabels.interval(report.groupBy())
                + "\n" + ReportLabels.GENERATED_AT + ": " + ReportLabels.dateTime(report.generatedAt())
                + "    " + ReportLabels.CURRENCY + ": " + ReportLabels.CURRENCY_VALUE;
        Paragraph infoParagraph = new Paragraph(info, normalFont);
        infoParagraph.setAlignment(Element.ALIGN_CENTER);
        document.add(infoParagraph);
    }

    private void writeBalance(Document document, BalanceSummary balance) {
        document.add(section(ReportLabels.BALANCE_SECTION));

        PdfPTable summary = keyValueTable();
        keyValue(summary, ReportLabels.OPENING_BALANCE, ReportLabels.money(balance.openingBalance()), normalFont);
        keyValue(summary, ReportLabels.CLOSING_BALANCE, ReportLabels.money(balance.closingBalance()), normalFont);
        keyValue(summary, ReportLabels.NET_CHANGE, ReportLabels.money(balance.netChange()), normalFont);
        keyValue(summary, ReportLabels.ACCOUNT_COUNT, ReportLabels.count(balance.accountCount()), normalFont);
        document.add(summary);

        PdfPTable tiers = table(2, 4, 2, 3);
        header(tiers, ReportLabels.TIER_HEADERS);
        for (TierBalance tier : balance.tiers()) {
            tiers.addCell(text(ReportLabels.tier(tier.tier()), normalFont));
            tiers.addCell(text(ReportLabels.tierRange(tier), normalFont));
            tiers.addCell(number(ReportLabels.count(tier.accountCount()), normalFont));
            tiers.addCell(number(ReportLabels.money(tier.totalBalance()), normalFont));
        }
        tiers.addCell(text(ReportLabels.TOTAL, boldFont));
        tiers.addCell(text("", boldFont));
        tiers.addCell(number(ReportLabels.count(balance.accountCount()), boldFont));
        tiers.addCell(number(ReportLabels.money(balance.closingBalance()), boldFont));
        document.add(tiers);
    }

    private void writeTransactions(Document document, TransactionSummary transactions) {
        document.add(section(ReportLabels.TRANSACTION_SECTION));

        PdfPTable types = table(3, 2, 3, 3);
        header(types, ReportLabels.TYPE_HEADERS);
        for (TypeSummary type : transactions.byType()) {
            types.addCell(text(ReportLabels.type(type.transactionType()), normalFont));
            types.addCell(number(ReportLabels.count(type.transactionCount()), normalFont));
            types.addCell(number(ReportLabels.money(type.totalAmount()), normalFont));
            types.addCell(number(ReportLabels.money(type.totalFee()), normalFont));
        }
        // Tổng số tiền của mọi loại không có nghĩa (cộng cả tiền vào lẫn tiền ra) nên
        // để trống
        types.addCell(text(ReportLabels.TOTAL, boldFont));
        types.addCell(number(ReportLabels.count(transactions.transactionCount()), boldFont));
        types.addCell(number("", boldFont));
        types.addCell(number(ReportLabels.money(transactions.totalFee()), boldFont));
        document.add(types);

        PdfPTable totals = keyValueTable();
        keyValue(totals, ReportLabels.TOTAL_INFLOW, ReportLabels.money(transactions.totalInflow()), normalFont);
        keyValue(totals, ReportLabels.TOTAL_OUTFLOW, ReportLabels.money(transactions.totalOutflow()), normalFont);
        keyValue(totals, ReportLabels.TOTAL_FEE, ReportLabels.money(transactions.totalFee()), boldFont);
        document.add(totals);
    }

    private void writeTrend(Document document, FinancialReportResponse report) {
        document.add(section(ReportLabels.TREND_SECTION));

        PdfPTable trend = table(2, 2, 2, 3, 3, 2.5f, 3);
        header(trend, ReportLabels.TREND_HEADERS);
        trend.setHeaderRows(1); // lặp lại dòng tiêu đề cột ở mỗi trang khi bảng dài
        for (TrendPoint point : report.trend()) {
            trend.addCell(text(ReportLabels.date(point.periodStart()), normalFont));
            trend.addCell(text(ReportLabels.date(point.periodEnd()), normalFont));
            trend.addCell(number(ReportLabels.count(point.transactionCount()), normalFont));
            trend.addCell(number(ReportLabels.money(point.inflow()), normalFont));
            trend.addCell(number(ReportLabels.money(point.outflow()), normalFont));
            trend.addCell(number(ReportLabels.money(point.totalFee()), normalFont));
            trend.addCell(number(ReportLabels.money(point.netFlow()), normalFont));
        }
        TransactionSummary total = report.transactions();
        PdfPCell totalLabel = text(ReportLabels.TOTAL, boldFont);
        totalLabel.setColspan(2);
        trend.addCell(totalLabel);
        trend.addCell(number(ReportLabels.count(total.transactionCount()), boldFont));
        trend.addCell(number(ReportLabels.money(total.totalInflow()), boldFont));
        trend.addCell(number(ReportLabels.money(total.totalOutflow()), boldFont));
        trend.addCell(number(ReportLabels.money(total.totalFee()), boldFont));
        trend.addCell(number(ReportLabels.money(report.balance().netChange()), boldFont));
        document.add(trend);
    }

    private Paragraph section(String title) {
        Paragraph paragraph = new Paragraph(title, sectionFont);
        paragraph.setSpacingBefore(14);
        return paragraph;
    }

    private static PdfPTable table(float... relativeWidths) {
        PdfPTable table = new PdfPTable(relativeWidths);
        table.setWidthPercentage(100);
        table.setSpacingBefore(6);
        return table;
    }

    // Bảng 2 cột nhãn - giá trị, rộng nửa trang, căn trái
    private static PdfPTable keyValueTable() {
        PdfPTable table = table(3, 2);
        table.setWidthPercentage(60);
        table.setHorizontalAlignment(Element.ALIGN_LEFT);
        return table;
    }

    private void keyValue(PdfPTable table, String label, String value, Font font) {
        table.addCell(text(label, font));
        table.addCell(number(value, font));
    }

    private void header(PdfPTable table, String... labels) {
        for (String label : labels) {
            PdfPCell cell = cell(label, boldFont, Element.ALIGN_CENTER);
            cell.setBackgroundColor(HEADER_BACKGROUND);
            table.addCell(cell);
        }
    }

    private static PdfPCell text(String value, Font font) {
        return cell(value, font, Element.ALIGN_LEFT);
    }

    private static PdfPCell number(String value, Font font) {
        return cell(value, font, Element.ALIGN_RIGHT);
    }

    private static PdfPCell cell(String value, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(value, font));
        cell.setHorizontalAlignment(alignment);
        cell.setPadding(CELL_PADDING);
        return cell;
    }

    // "Trang 1", "Trang 2"... giữa chân trang
    private HeaderFooter pageNumberFooter() {
        HeaderFooter footer = new HeaderFooter(new Phrase("Trang ", normalFont), true);
        footer.setAlignment(Element.ALIGN_CENTER);
        footer.setBorder(Rectangle.NO_BORDER);
        return footer;
    }

    private static BaseFont loadFont(String path) {
        try {
            return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load PDF font " + path, e);
        }
    }
}
