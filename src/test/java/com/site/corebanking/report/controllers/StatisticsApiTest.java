package com.site.corebanking.report.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.site.corebanking.AdminMockMvcConfig;

/**
 * Chạy thật qua HTTP -> service -> query trên H2 (schema từ Flyway). DB dùng chung với các test khác và dữ liệu
 * được commit thật, nên mỗi test so sánh thống kê trước / sau khi tự tạo dữ liệu (chênh lệch), không so giá trị tuyệt đối.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AdminMockMvcConfig.class)
class StatisticsApiTest {

    private static final String TIER_URL = "/statistics/accounts/by-tier";
    private static final String LOCATION_URL = "/statistics/customers/by-location";
    private static final AtomicInteger SEQ = new AtomicInteger(ThreadLocalRandom.current().nextInt(10_000_000));

    @Autowired
    private MockMvc mockMvc;

    @Test
    void accounts_by_tier_classifies_open_accounts_by_current_balance() throws Exception {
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
        assertThat(delta(before, after, "$.totalAccounts")).isEqualTo(3);
        assertThat(delta(before, after, "$.totalTransactions")).isEqualTo(4);

        // Đủ mọi hạng theo thứ tự số dư, kèm mốc
        assertThat(JsonPath.<List<String>>read(after, "$.tiers[*].tier")).containsExactly("LOW", "MEDIUM", "HIGH");
        assertThat(JsonPath.<Number>read(after, "$.tiers[0].maxBalance").longValue()).isEqualTo(10_000_000L);
        assertThat(JsonPath.<Number>read(after, "$.tiers[2].minBalance").longValue()).isEqualTo(100_000_000L);
        assertThat(JsonPath.<Object>read(after, "$.tiers[2].maxBalance")).isNull();

        // Hạng theo số dư hiện tại: rút 1 đồng (phí làm tròn về 0) -> MEDIUM rơi xuống LOW, mang theo giao dịch
        postJson("/transactions/withdraw", cashBody(medium, "1")).andExpect(status().isCreated());
        String afterWithdraw = fetch(TIER_URL);
        assertThat(tierDelta(after, afterWithdraw, "MEDIUM", "accountCount")).isEqualTo(-1);
        assertThat(tierDelta(after, afterWithdraw, "MEDIUM", "transactionCount")).isEqualTo(-1);
        assertThat(tierDelta(after, afterWithdraw, "LOW", "accountCount")).isEqualTo(1);
        assertThat(tierDelta(after, afterWithdraw, "LOW", "transactionCount")).isEqualTo(2);
    }

    @Test
    void customers_by_location_counts_per_region_and_province() throws Exception {
        String before = fetch(LOCATION_URL);

        createCustomer("01"); // Hà Nội - NORTH
        createCustomer("01");
        createCustomer("48"); // Đà Nẵng - CENTRAL
        long deleted = id(createCustomer("48"));
        mockMvc.perform(delete("/customers/{id}", deleted)).andExpect(status().isNoContent());

        String after = fetch(LOCATION_URL);
        assertThat(delta(before, after, "$.totalCustomers")).isEqualTo(3);
        assertThat(regionDelta(before, after, "NORTH")).isEqualTo(2);
        assertThat(regionDelta(before, after, "CENTRAL")).isEqualTo(1);
        assertThat(regionDelta(before, after, "SOUTH")).isZero();
        assertThat(provinceDelta(before, after, "01")).isEqualTo(2);
        assertThat(provinceDelta(before, after, "48")).isEqualTo(1);

        // Đủ 3 vùng, đủ 34 tỉnh (kể cả tỉnh chưa có khách hàng); trong mỗi vùng tỉnh đông nhất trước
        assertThat(JsonPath.<List<String>>read(after, "$.regions[*].region"))
                .containsExactly("NORTH", "CENTRAL", "SOUTH");
        assertThat(JsonPath.<List<String>>read(after, "$.regions[*].provinces[*].code")).hasSize(34);
        for (int i = 0; i < 3; i++) {
            List<Integer> counts = JsonPath.read(after, "$.regions[" + i + "].provinces[*].customerCount");
            assertThat(counts).isSortedAccordingTo(Comparator.reverseOrder());
        }
    }

    /** Trả về JSON của khách hàng vừa tạo. */
    private String createCustomer(String provinceCode) throws Exception {
        int seq = SEQ.incrementAndGet() % 100_000_000;
        return postJson("/customers", """
                {"fullName": "Stat %1$d", "cccd": "098%1$09d", "phone": "07%1$08d", "email": "stat%1$d@example.com",
                 "provinceCode": "%2$s"}""".formatted(seq, provinceCode))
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
        return delta(before, after, "$.tiers[?(@.tier == '" + tier + "')]." + field);
    }

    private static long regionDelta(String before, String after, String region) {
        return delta(before, after, "$.regions[?(@.region == '" + region + "')].customerCount");
    }

    private static long provinceDelta(String before, String after, String code) {
        return delta(before, after, "$.regions[*].provinces[?(@.code == '" + code + "')].customerCount");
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
