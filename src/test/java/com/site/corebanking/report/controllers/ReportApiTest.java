package com.site.corebanking.report.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.site.corebanking.AdminMockMvcConfig;
import com.site.corebanking.report.constants.MessageErrorReport;
import com.site.corebanking.report.dto.query.FinancialReportQuery;
import com.site.corebanking.report.enums.ReportIntervalEnum;
import com.site.corebanking.report.services.FinancialReportService;

import tools.jackson.databind.json.JsonMapper;

/**
 * Chạy thật qua HTTP -> service -> query trên H2 (schema từ Flyway). DB dùng chung với các test khác và dữ liệu
 * được commit thật, nên báo cáo kỳ hiện tại được so trước / sau khi tự tạo giao dịch (chênh lệch).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AdminMockMvcConfig.class)
class ReportApiTest {

    private static final String EXPORT_URL = "/reports/financial/export";
    private static final AtomicInteger SEQ = new AtomicInteger(ThreadLocalRandom.current().nextInt(10_000_000));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FinancialReportService financialReportService;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void report_of_today_reflects_new_transactions_balances_and_fees() throws Exception {
        String today = LocalDate.now().toString();
        String before = report(today, today, ReportIntervalEnum.DAY);

        String cusNo = createCustomer();
        long source = createAccount(cusNo);
        long destination = createAccount(cusNo);
        postJson("/transactions/deposit", cashBody(source, "1000000")).andExpect(status().isCreated());
        postJson("/transactions/withdraw", cashBody(source, "100000")).andExpect(status().isCreated()); // phí 100
        postJson("/transactions/transfer", """
                {"fromAccountId": %d, "toAccountId": %d, "amount": 200000, "location": "Internet Banking"}"""
                .formatted(source, destination)).andExpect(status().isCreated()); // phí 100

        String after = report(today, today, ReportIntervalEnum.DAY);

        // Giao dịch: nạp + rút + 2 bút toán chuyển khoản
        assertThat(delta(before, after, "$.transactions.transactionCount")).isEqualByComparingTo("4");
        assertThat(delta(before, after, "$.transactions.totalInflow")).isEqualByComparingTo("1200000");
        assertThat(delta(before, after, "$.transactions.totalOutflow")).isEqualByComparingTo("300000");
        assertThat(delta(before, after, "$.transactions.totalFee")).isEqualByComparingTo("200");
        assertThat(typeDelta(before, after, "WITHDRAW", "totalFee")).isEqualByComparingTo("100");
        assertThat(typeDelta(before, after, "TRANSFER_OUT", "totalFee")).isEqualByComparingTo("100");
        assertThat(typeDelta(before, after, "TRANSFER_IN", "totalAmount")).isEqualByComparingTo("200000");

        // Số dư: 2 tài khoản mới (699.800 và 200.000, hạng LOW) chỉ làm đổi số dư cuối kỳ, không đổi đầu kỳ
        assertThat(delta(before, after, "$.balance.closingBalance")).isEqualByComparingTo("899800");
        assertThat(delta(before, after, "$.balance.openingBalance")).isEqualByComparingTo("0");
        assertThat(delta(before, after, "$.balance.accountCount")).isEqualByComparingTo("2");
        assertThat(tierDelta(before, after, "LOW", "accountCount")).isEqualByComparingTo("2");
        assertThat(tierDelta(before, after, "LOW", "totalBalance")).isEqualByComparingTo("899800");

        // Kỳ 1 ngày theo DAY: đúng 1 điểm xu hướng; số dư cuối - đầu = dòng tiền ròng của xu hướng
        assertThat(JsonPath.<List<String>>read(after, "$.trend[*].periodStart")).containsExactly(today);
        assertThat(delta(before, after, "$.trend[0].netFlow")).isEqualByComparingTo("899800");
        assertThat(number(after, "$.balance.closingBalance").subtract(number(after, "$.balance.openingBalance")))
                .isEqualByComparingTo(number(after, "$.trend[0].netFlow"));
    }

    @Test
    void past_period_without_accounts_lists_every_week_clipped_to_the_period() throws Exception {
        // 01/01/2020 là thứ Tư: tuần đầu 01-05/01, tuần cuối 27-31/01
        String json = report("2020-01-01", "2020-01-31", ReportIntervalEnum.WEEK);

        assertThat(JsonPath.<List<String>>read(json, "$.trend[*].periodStart"))
                .containsExactly("2020-01-01", "2020-01-06", "2020-01-13", "2020-01-20", "2020-01-27");
        assertThat(JsonPath.<List<String>>read(json, "$.trend[*].periodEnd"))
                .containsExactly("2020-01-05", "2020-01-12", "2020-01-19", "2020-01-26", "2020-01-31");
        assertThat(number(json, "$.transactions.transactionCount")).isEqualByComparingTo("0");
        assertThat(number(json, "$.balance.openingBalance")).isEqualByComparingTo("0");
        assertThat(number(json, "$.balance.closingBalance")).isEqualByComparingTo("0");
        assertThat(JsonPath.<List<String>>read(json, "$.balance.tiers[*].tier"))
                .containsExactly("LOW", "MEDIUM", "HIGH");
        assertThat(JsonPath.<List<String>>read(json, "$.transactions.byType[*].transactionType"))
                .containsExactly("DEPOSIT", "WITHDRAW", "TRANSFER_IN", "TRANSFER_OUT", "MAINTENANCE_FEE");
    }

    @Test
    void export_excel_downloads_an_xlsx_file() throws Exception {
        byte[] file = mockMvc.perform(get(EXPORT_URL)
                .param("fromDate", "2026-01-01").param("toDate", "2026-01-31").param("format", "EXCEL"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"financial-report_2026-01-01_2026-01-31.xlsx\""))
                .andReturn().getResponse().getContentAsByteArray();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            assertThat(workbook.getSheetName(0)).isEqualTo("Tổng quan");
            assertThat(workbook.getSheetAt(1).getLastRowNum()).isEqualTo(32); // tiêu đề + 31 ngày + tổng
        }
    }

    @Test
    void export_pdf_downloads_a_pdf_file() throws Exception {
        byte[] file = mockMvc.perform(get(EXPORT_URL)
                .param("fromDate", "2026-01-01").param("toDate", "2026-12-31").param("groupBy", "MONTH")
                .param("format", "PDF"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"financial-report_2026-01-01_2026-12-31.pdf\""))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(file, 0, 5)).isEqualTo("%PDF-");
    }

    @Test
    void invalid_period_is_rejected_with_400() throws Exception {
        mockMvc.perform(get(EXPORT_URL).param("format", "EXCEL").param("toDate", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("fromDate: From date is required"));
        mockMvc.perform(get(EXPORT_URL).param("format", "EXCEL").param("fromDate", "2026-02-01").param("toDate", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorReport.INVALID_DATE_RANGE));
        mockMvc.perform(get(EXPORT_URL).param("format", "EXCEL").param("fromDate", "2025-01-01").param("toDate", "2026-01-02"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorReport.PERIOD_TOO_LONG));
        mockMvc.perform(get(EXPORT_URL).param("format", "EXCEL").param("fromDate", "2026-01-01").param("toDate", "2026-01-31")
                .param("groupBy", "YEAR"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void export_without_valid_format_is_rejected_with_400() throws Exception {
        mockMvc.perform(get(EXPORT_URL).param("fromDate", "2026-01-01").param("toDate", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("format: is required"));
        mockMvc.perform(get(EXPORT_URL).param("fromDate", "2026-01-01").param("toDate", "2026-01-31")
                .param("format", "DOCX"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("format: invalid value"));
    }

    /** Số liệu dùng để xuất file, dạng JSON để dễ so sánh. */
    private String report(String fromDate, String toDate, ReportIntervalEnum groupBy) {
        return jsonMapper.writeValueAsString(financialReportService.generate(
                new FinancialReportQuery(LocalDate.parse(fromDate), LocalDate.parse(toDate), groupBy)));
    }

    private String createCustomer() throws Exception {
        int seq = SEQ.incrementAndGet() % 100_000_000;
        return JsonPath.read(postJson("/customers", """
                {"fullName": "Report %1$d", "cccd": "097%1$09d", "phone": "08%1$08d", "email": "report%1$d@example.com",
                 "provinceCode": "79"}""".formatted(seq))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.cusNo");
    }

    private long createAccount(String cusNo) throws Exception {
        return id(postJson("/accounts", """
                {"cusNo": "%s", "transactionLimit": 1000000000}""".formatted(cusNo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private static String cashBody(long accountId, String amount) {
        return """
                {"accountId": %d, "amount": %s, "location": "Quay giao dịch"}""".formatted(accountId, amount);
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static BigDecimal typeDelta(String before, String after, String type, String field) {
        return delta(before, after, "$.transactions.byType[?(@.transactionType == '" + type + "')]." + field);
    }

    private static BigDecimal tierDelta(String before, String after, String tier, String field) {
        return delta(before, after, "$.balance.tiers[?(@.tier == '" + tier + "')]." + field);
    }

    private static BigDecimal delta(String before, String after, String path) {
        return number(after, path).subtract(number(before, path));
    }

    // Path trả về 1 số, hoặc danh sách đúng 1 phần tử khi có filter [?(...)]
    private static BigDecimal number(String json, String path) {
        Object value = JsonPath.read(json, path);
        if (value instanceof List<?> list) {
            assertThat(list).as(path).hasSize(1);
            value = list.get(0);
        }
        return new BigDecimal(value.toString());
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
