package com.site.corebanking.report.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.AdminMockMvcConfig;
import com.site.corebanking.core.services.ExportPdfService;
import com.site.corebanking.core.utils.ExportTable;
import com.site.corebanking.report.constants.MessageErrorReport;
import com.site.corebanking.report.enums.ReportFormatEnum;

/** Chạy thật qua HTTP -> service -> query trên H2, rồi mở lại file đã xuất để kiểm tra nội dung. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AdminMockMvcConfig.class)
class ReportApiTest {

    private static final String EXPORT_URL = "/reports/financial/export";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ExportPdfService exportPdfService;

    @Test
    @Transactional // dữ liệu mẫu năm 2001 được rollback sau test
    void export_excel_contains_fee_balances_and_daily_trend() throws Exception {
        insertSampleData();

        byte[] file = mockMvc.perform(get(EXPORT_URL).param("fromDate", "2001-12-10").param("toDate", "2001-12-16"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, ReportFormatEnum.EXCEL.getContentType()))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"financial-report_2001-12-10_2001-12-16.xlsx\""))
                .andReturn().getResponse().getContentAsByteArray();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            assertThat(rows(workbook.getSheet("Tổng quan"))).containsExactly(
                    List.of("Từ ngày", "Đến ngày", "Tổng phí đã thu"),
                    List.of("2001-12-10", "2001-12-16", "3,500.00"));
            assertThat(rows(workbook.getSheet("Số dư theo hạng"))).extracting(row -> row.get(0))
                    .containsExactly("Hạng tài khoản", "LOW", "MEDIUM", "HIGH");
            assertThat(rows(workbook.getSheet("Xu hướng giao dịch"))).containsExactly(
                    List.of("Ngày", "Số giao dịch", "Tổng tiền"),
                    List.of("2001-12-10", "2", "3,000,000.50"),
                    List.of("2001-12-16", "1", "3,000,000.00"));
        }
    }

    @Test
    @Transactional // dữ liệu mẫu năm 2001 được rollback sau test
    void export_pdf_contains_the_same_tables_in_vietnamese() throws Exception {
        insertSampleData();

        byte[] file = mockMvc.perform(get(EXPORT_URL).param("fromDate", "2001-12-10").param("toDate", "2001-12-16")
                .param("format", "PDF"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, ReportFormatEnum.PDF.getContentType()))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"financial-report_2001-12-10_2001-12-16.pdf\""))
                .andReturn().getResponse().getContentAsByteArray();

        // Chữ có dấu chỉ đọc lại đúng khi font nhúng có đủ ký tự tiếng Việt
        assertThat(pageText(file, 1)).contains("BÁO CÁO TÀI CHÍNH", "Tổng phí đã thu", "3,500.00",
                "Số dư theo hạng", "MEDIUM", "Xu hướng giao dịch", "2001-12-10", "3,000,000.50", "2001-12-16");
    }

    @Test
    void export_pdf_without_transactions_still_shows_the_column_headers() throws Exception {
        byte[] file = mockMvc.perform(get(EXPORT_URL).param("fromDate", "2002-01-01").param("toDate", "2002-01-31")
                .param("format", "PDF"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(pageText(file, 1)).contains("Xu hướng giao dịch", "Số giao dịch", "Tổng tiền");
    }

    @Test
    void export_pdf_repeats_the_column_headers_on_every_page() throws Exception {
        List<List<Object>> rows = IntStream.rangeClosed(1, 100).mapToObj(i -> List.<Object>of("Dòng " + i, i)).toList();

        byte[] file = exportPdfService.export("Bảng dài",
                List.of(new ExportTable("Bảng", List.of("Tên cột", "Số"), rows)));

        assertThat(pageText(file, 2)).contains("Tên cột");
        assertThat(pageText(file, 3)).contains("Tên cột", "Dòng 100");
    }

    @Test
    void export_rejects_invalid_parameters() throws Exception {
        mockMvc.perform(get(EXPORT_URL).param("toDate", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("fromDate: is required"));
        mockMvc.perform(get(EXPORT_URL).param("fromDate", "2026-02-01").param("toDate", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorReport.INVALID_DATE_RANGE));
        mockMvc.perform(get(EXPORT_URL).param("fromDate", "2026-01-01").param("toDate", "2026-01-31")
                .param("format", "DOCX"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("format: invalid value"));
    }

    private void insertSampleData() {
        jdbcTemplate.update("""
                INSERT INTO customers (cus_no, cccd, full_name, phone, email, province_code, is_deleted, created_at, updated_at)
                VALUES ('RPT1', '096000000001', 'Report', '0960000001', 'report1@example.com', '79', false, now(), now())""");
        jdbcTemplate.update("""
                INSERT INTO accounts (id, cus_no, balance, transaction_limit, account_status, created_at)
                VALUES (990001, 'RPT1', 1500000.50, 1, 'ACTIVE', now())""");
        insertTransaction("DEPOSIT", "1000000", "0", "2001-12-10 08:00:00");
        insertTransaction("WITHDRAW", "2000000.50", "2000", "2001-12-10 09:00:00");
        insertTransaction("TRANSFER_OUT", "3000000", "1500", "2001-12-16 10:00:00");
    }

    private static String pageText(byte[] pdf, int page) throws IOException {
        try (PdfReader reader = new PdfReader(pdf)) {
            return new PdfTextExtractor(reader).getTextFromPage(page);
        }
    }

    private void insertTransaction(String type, String amount, String fee, String time) {
        jdbcTemplate.update("""
                INSERT INTO transaction (account_id, transaction_type, amount, fee, location, transaction_time)
                VALUES (990001, ?, CAST(? AS NUMERIC(19,2)), CAST(? AS NUMERIC(19,2)), 'Quay', CAST(? AS TIMESTAMP))""",
                type, amount, fee, time);
    }

    /** Nội dung sheet đúng như người dùng nhìn thấy trong Excel. */
    private static List<List<String>> rows(Sheet sheet) {
        DataFormatter formatter = new DataFormatter(Locale.US);
        List<List<String>> rows = new ArrayList<>();
        for (Row row : sheet) {
            List<String> cells = new ArrayList<>();
            row.forEach(cell -> cells.add(formatter.formatCellValue(cell)));
            rows.add(cells);
        }
        return rows;
    }
}
