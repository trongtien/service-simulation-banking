package com.site.corebanking.report.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.site.corebanking.AdminMockMvcConfig;
import com.site.corebanking.core.enums.ReportTimeAnnualTypeEnum;
import com.site.corebanking.report.constants.MessageErrorReport;
import com.site.corebanking.report.dto.responses.SummaryFinancialReportResponse;
import com.site.corebanking.report.services.SummaryFinancialReportService;

/**
 * Chạy thật qua HTTP -> service -> query trên H2 (schema từ Flyway). DB dùng chung với các test khác và dữ liệu
 * được commit thật, nên mỗi test so sánh thống kê trước / sau khi tự tạo dữ liệu (chênh lệch), không so giá trị tuyệt đối.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AdminMockMvcConfig.class)
class StatisticsApiTest {

    private static final String TIER_URL = "/statistics/total-account-transaction-by-tier";
    private static final String PROVINCE_URL = "/statistics/total-customer-by-province";
    private static final String ANNUAL_URL = "/statistics/summary-transaction-by-annual";
    private static final AtomicInteger SEQ = new AtomicInteger(ThreadLocalRandom.current().nextInt(10_000_000));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SummaryFinancialReportService summaryFinancialReportService;

    @Test
    void total_account_transaction_by_tier_classifies_open_accounts_by_current_balance() throws Exception {
        String before = fetch(TIER_URL);
        String cusNo = JsonPath.read(createCustomer("79"), "$.cusNo");

        long low = createAccount(cusNo);
        deposit(low, "9999999.99"); // ngay dưới mốc MEDIUM
        long medium = createAccount(cusNo);
        deposit(medium, "10000000"); // đúng mốc MEDIUM
        long high = createAccount(cusNo);
        deposit(high, "60000000");
        deposit(high, "40000000"); // đúng mốc HIGH, 2 giao dịch
        putJson("/accounts/" + high, """
                {"transactionLimit": 1000000000, "accountStatus": "LOCKED", "statusReason": "Nghi ngo gian lan"}""")
                .andExpect(status().isOk()); // LOCKED vẫn được thống kê

        // Tài khoản đã đóng (số dư 0) và giao dịch của nó không được tính
        long closed = createAccount(cusNo);
        deposit(closed, "10");
        postJson("/transactions/withdraw", cashBody(closed, "9.99")).andExpect(status().isCreated());
        mockMvc.perform(delete("/accounts/{id}", closed).param("reason", "Dong tai khoan")).andExpect(status().isNoContent());

        String after = fetch(TIER_URL);
        assertThat(tierDelta(before, after, "LOW", "accountCount")).isEqualTo(1);
        assertThat(tierDelta(before, after, "LOW", "transactionCount")).isEqualTo(1);
        assertThat(tierDelta(before, after, "MEDIUM", "accountCount")).isEqualTo(1);
        assertThat(tierDelta(before, after, "MEDIUM", "transactionCount")).isEqualTo(1);
        assertThat(tierDelta(before, after, "HIGH", "accountCount")).isEqualTo(1);
        assertThat(tierDelta(before, after, "HIGH", "transactionCount")).isEqualTo(2);
        assertThat(tierDelta(before, after, "HIGH", "totalBalance")).isEqualTo(100_000_000); // 2 giao dịch, số dư tính 1 lần

        // Đủ mọi hạng theo thứ tự số dư
        assertThat(JsonPath.<List<String>>read(after, "$[*].tier")).containsExactly("LOW", "MEDIUM", "HIGH");

        // Hạng theo số dư hiện tại: rút 1 đồng (phí làm tròn về 0) -> MEDIUM rơi xuống LOW, mang theo giao dịch
        postJson("/transactions/withdraw", cashBody(medium, "1")).andExpect(status().isCreated());
        String afterWithdraw = fetch(TIER_URL);
        assertThat(tierDelta(after, afterWithdraw, "MEDIUM", "accountCount")).isEqualTo(-1);
        assertThat(tierDelta(after, afterWithdraw, "MEDIUM", "transactionCount")).isEqualTo(-1);
        assertThat(tierDelta(after, afterWithdraw, "LOW", "accountCount")).isEqualTo(1);
        assertThat(tierDelta(after, afterWithdraw, "LOW", "transactionCount")).isEqualTo(2);
    }

    @Test
    void total_customer_by_province_counts_active_customers() throws Exception {
        String before = fetch(PROVINCE_URL);

        createCustomer("01"); // Hà Nội - NORTH
        createCustomer("01");
        createCustomer("48"); // Đà Nẵng - CENTRAL
        long deleted = id(createCustomer("48"));
        mockMvc.perform(delete("/customers/{id}", deleted)).andExpect(status().isNoContent());

        String after = fetch(PROVINCE_URL);
        assertThat(provinceDelta(before, after, "01")).isEqualTo(2);
        assertThat(provinceDelta(before, after, "48")).isEqualTo(1); // khách hàng đã xóa không được tính
        assertThat(provinceDelta(before, after, "79")).isZero();

        // Đủ 34 tỉnh (kể cả tỉnh chưa có khách hàng), tỉnh đông nhất trước, kèm tên và vùng miền
        List<Integer> counts = JsonPath.read(after, "$[*].customerCount");
        assertThat(counts).hasSize(34).isSortedAccordingTo(Comparator.reverseOrder());
        assertThat(JsonPath.<List<String>>read(after, "$[?(@.provinceCode == '01')].provinceName"))
                .containsExactly("Hà Nội");
        assertThat(JsonPath.<List<String>>read(after, "$[?(@.provinceCode == '01')].region"))
                .containsExactly("NORTH");
    }

    @Test
    @Transactional // giao dịch mẫu năm 2001 được rollback sau test
    void summary_transaction_by_annual_returns_metrics_of_the_date_range() throws Exception {
        long account = createAccount(JsonPath.read(createCustomer("79"), "$.cusNo"));
        insertTransaction(account, "DEPOSIT", "10000000", "0", "2001-12-09 23:59:59"); // trước kỳ
        insertTransaction(account, "WITHDRAW", "2000000", "2000", "2001-12-10 00:00:00"); // đúng lúc bắt đầu
        insertTransaction(account, "TRANSFER_OUT", "3000000", "1500", "2001-12-11 10:00:00");
        insertTransaction(account, "TRANSFER_IN", "3000000", "0", "2001-12-11 10:00:00"); // không tính
        insertTransaction(account, "MAINTENANCE_FEE", "10000", "0", "2001-12-12 01:00:00"); // không tính
        insertTransaction(account, "DEPOSIT", "1000000", "0", "2001-12-16 23:59:59.999999"); // cuối ngày cuối vẫn tính
        insertTransaction(account, "DEPOSIT", "5000000", "0", "2001-12-17 00:00:00"); // sau kỳ

        String json = fetch(ANNUAL_URL + "?fromDate=2001-12-10&toDate=2001-12-16");

        assertThat(number(json, "$.transactionCount")).isEqualTo(3);
        assertThat(number(json, "$.totalAmount")).isEqualTo(6_000_000);
        assertThat(number(json, "$.maxAmount")).isEqualTo(3_000_000);
        assertThat(number(json, "$.minAmount")).isEqualTo(1_000_000);
        assertThat(number(json, "$.averageAmount")).isEqualTo(2_000_000);
        assertThat(number(json, "$.totalFee")).isEqualTo(3_500);

        // Lọc theo loại giao dịch: 1 loại, nhiều loại, và bỏ qua phần tử rỗng
        String range = ANNUAL_URL + "?fromDate=2001-12-10&toDate=2001-12-16&transactionTypes=";
        assertThat(number(fetch(range + "TRANSFER_IN"), "$.totalAmount")).isEqualTo(3_000_000);
        assertThat(number(fetch(range + "DEPOSIT,WITHDRAW"), "$.totalAmount")).isEqualTo(3_000_000);
        assertThat(number(fetch(range + "DEPOSIT,"), "$.transactionCount")).isEqualTo(1);
        assertThat(fetch(range)).isEqualTo(json);
    }

    @Test
    @Transactional // giao dịch mẫu năm 2001 được rollback sau test
    void summary_financial_report_returns_balance_daily_trend_and_fee() throws Exception {
        long account = createAccount(JsonPath.read(createCustomer("79"), "$.cusNo"));
        insertTransaction(account, "DEPOSIT", "1000000", "0", "2001-12-10 00:00:00");
        insertTransaction(account, "WITHDRAW", "2000000", "2000", "2001-12-10 10:00:00");
        insertTransaction(account, "TRANSFER_OUT", "3000000", "1500", "2001-12-16 23:59:59.999999");
        insertTransaction(account, "TRANSFER_IN", "3000000", "0", "2001-12-16 10:00:00"); // không tính
        insertTransaction(account, "DEPOSIT", "5000000", "0", "2001-12-17 00:00:00"); // sau kỳ

        SummaryFinancialReportResponse report = summaryFinancialReportService.execute(
                LocalDate.parse("2001-12-10"), LocalDate.parse("2001-12-16"));

        assertThat(report.balances()).hasSize(3);
        assertThat(report.totalFee()).isEqualByComparingTo("3500");
        assertThat(report.trends()).hasSize(2); // ngày không có giao dịch thì không có dòng
        assertThat(report.trends().get(0).transactionDate()).isEqualTo("2001-12-10");
        assertThat(report.trends().get(0).transactionCount()).isEqualTo(2);
        assertThat(report.trends().get(0).totalAmount()).isEqualByComparingTo("3000000");
        assertThat(report.trends().get(1).transactionDate()).isEqualTo("2001-12-16");
        assertThat(report.trends().get(1).totalAmount()).isEqualByComparingTo("3000000");
    }

    @Test
    void summary_transaction_by_annual_accepts_every_type() throws Exception {
        String today = LocalDate.now().toString();
        assertThat(fetch(ANNUAL_URL)).isEqualTo(fetch(ANNUAL_URL + "?type=DAY")); // mặc định: hôm nay
        assertThat(fetch(ANNUAL_URL + "?type=DAY"))
                .isEqualTo(fetch(ANNUAL_URL + "?fromDate=" + today + "&toDate=" + today));
        for (ReportTimeAnnualTypeEnum type : ReportTimeAnnualTypeEnum.values()) {
            fetch(ANNUAL_URL + "?type=" + type);
        }
    }

    @Test
    void summary_transaction_by_annual_without_transactions_has_no_max_min_average() throws Exception {
        mockMvc.perform(get(ANNUAL_URL + "?fromDate=2002-01-01&toDate=2002-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionCount").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0))
                .andExpect(jsonPath("$.maxAmount").isEmpty())
                .andExpect(jsonPath("$.averageAmount").isEmpty());
    }

    @Test
    void summary_transaction_by_annual_defaults_to_today() throws Exception {
        deposit(createAccount(JsonPath.read(createCustomer("79"), "$.cusNo")), "1000000"); // hôm nay có giao dịch
        String today = fetch(ANNUAL_URL + "?type=DAY");
        assertThat(number(today, "$.transactionCount")).isPositive();

        for (String query : List.of("", "?type=WEEK&fromDate=2026-01-01&toDate=2026-01-31",
                "?fromDate=2026-02-01&toDate=2026-01-31")) {
            assertThat(fetch(ANNUAL_URL + query)).as(query).isEqualTo(today);
        }
    }

    @Test
    void summary_transaction_by_annual_rejects_incomplete_range_and_invalid_enum() throws Exception {
        for (String query : List.of("?fromDate=2026-01-01", "?toDate=2026-01-31", "?type=WEEK&fromDate=2026-01-01")) {
            mockMvc.perform(get(ANNUAL_URL + query)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(MessageErrorReport.INCOMPLETE_DATE_RANGE));
        }
        for (String param : List.of("type", "transactionTypes")) {
            mockMvc.perform(get(ANNUAL_URL + "?" + param + "=ABC")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(param + ": invalid value"));
        }
    }

    private void insertTransaction(long accountId, String type, String amount, String fee, String time) {
        jdbcTemplate.update("""
                INSERT INTO transaction (account_id, transaction_type, amount, fee, location, transaction_time)
                VALUES (?, ?, ?, ?, 'Quay giao dịch', CAST(? AS TIMESTAMP))""",
                accountId, type, new BigDecimal(amount), new BigDecimal(fee), time);
    }

    /** Trả về JSON của khách hàng vừa tạo. */
    private String createCustomer(String provinceCode) throws Exception {
        int seq = SEQ.incrementAndGet() % 100_000_000;
        return postJson("/customers", """
                {"fullName": "Stat %1$d", "cccd": "098%1$09d", "phone": "07%1$08d", "email": "stat%1$d@example.com",
                 "provinceCode": "%2$s", "customerTypeCode": "INDIVIDUAL"}""".formatted(seq, provinceCode))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private long createAccount(String cusNo) throws Exception {
        return id(postJson("/accounts", """
                {"cusNo": "%s", "transactionLimit": 1000000000}""".formatted(cusNo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private void deposit(long accountId, String amount) throws Exception {
        postJson("/transactions/deposit", cashBody(accountId, amount)).andExpect(status().isCreated());
    }

    private static String cashBody(long accountId, String amount) {
        return """
                {"accountId": %d, "amount": %s, "location": "Quay giao dịch"}""".formatted(accountId, amount);
    }

    private String fetch(String url) throws Exception {
        return mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions putJson(String url, String body) throws Exception {
        return mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long tierDelta(String before, String after, String tier, String field) {
        return delta(before, after, "$[?(@.tier == '" + tier + "')]." + field);
    }

    private static long provinceDelta(String before, String after, String code) {
        return delta(before, after, "$[?(@.provinceCode == '" + code + "')].customerCount");
    }

    // Path trả về 1 số, hoặc danh sách đúng 1 phần tử khi có filter [?(...)]
    private static long delta(String before, String after, String path) {
        return number(after, path) - number(before, path);
    }

    private static long number(String json, String path) {
        Object value = JsonPath.read(json, path);
        if (value instanceof List<?> list) {
            assertThat(list).as(path).hasSize(1);
            value = list.get(0);
        }
        return ((Number) value).longValue();
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
