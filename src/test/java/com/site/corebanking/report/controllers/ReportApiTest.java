package com.site.corebanking.report.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.AdminMockMvcConfig;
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

    @Test
    @Transactional // dữ liệu mẫu năm 2001 được rollback sau test
    void export_excel_contains_fee_balances_and_daily_trend() throws Exception {
        jdbcTemplate.update("""
                INSERT INTO customers (cus_no, cccd, full_name, phone, email, province_code, is_deleted, created_at, updated_at)
                VALUES ('RPT1', '096000000001', 'Report', '0960000001', 'report1@example.com', '79', false, now(), now())""");
        jdbcTemplate.update("""
                INSERT INTO accounts (id, cus_no, balance, transaction_limit, account_status, created_at)
                VALUES (990001, 'RPT1', 1500000.50, 1, 'ACTIVE', now())""");
        insertTransaction("DEPOSIT", "1000000", "0", "2001-12-10 08:00:00");
        insertTransaction("WITHDRAW", "2000000.50", "2000", "2001-12-10 09:00:00");
        insertTransaction("TRANSFER_OUT", "3000000", "1500", "2001-12-16 10:00:00");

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
    void export_rejects_missing_date_and_reversed_range() throws Exception {
        mockMvc.perform(get(EXPORT_URL).param("toDate", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("fromDate: is required"));
        mockMvc.perform(get(EXPORT_URL).param("fromDate", "2026-02-01").param("toDate", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorReport.INVALID_DATE_RANGE));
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
