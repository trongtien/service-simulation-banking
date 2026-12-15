package com.site.corebanking.payment.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.site.corebanking.AdminMockMvcConfig;
import com.site.corebanking.account.constants.MessageErrorCustomer;
import com.site.corebanking.payment.constants.MessageErrorTransaction;
import com.site.corebanking.payment.services.TransactionService;

/** Hạn mức giao dịch theo loại khách hàng, chạy thật qua HTTP -> service -> H2. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AdminMockMvcConfig.class)
class CustomerTypeLimitApiTest {

    /** Cao hơn hạn mức của mọi loại khách hàng. */
    private static final String HIGH_ACCOUNT_LIMIT = "90000000000";
    private static final AtomicInteger SEQ = new AtomicInteger(ThreadLocalRandom.current().nextInt(10_000_000));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionService transactionService;

    private record Customer(long id, String cusNo, int seq) {
    }

    // Các test khác dùng chung DB H2
    @AfterEach
    void restoreTypeLimit() {
        setTypeLimit("INDIVIDUAL", "500000000");
    }

    @Test
    void migration_seeds_customer_types() {
        assertThat(jdbcTemplate.queryForList("SELECT code FROM customer_types ORDER BY code", String.class))
                .containsExactly("BUSINESS", "INDIVIDUAL", "VIP");
    }

    @Test
    void customer_api_returns_and_validates_customer_type() throws Exception {
        Customer customer = createCustomer("VIP");

        mockMvc.perform(get("/customers/{id}", customer.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.customerTypeCode").value("VIP"))
                .andExpect(jsonPath("$.customerType").value("Khách hàng VIP"));
        mockMvc.perform(get("/customers").param("cusNo", customer.cusNo())).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].customerTypeCode").value("VIP"));
        changeType(customer, "BUSINESS").andExpect(status().isOk())
                .andExpect(jsonPath("$.customerTypeCode").value("BUSINESS"));

        changeType(customer, "GOLD").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorCustomer.INVALID_CUSTOMER_TYPE));
        changeType(customer, "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("customerTypeCode")));
    }

    @ParameterizedTest
    @CsvSource({ "INDIVIDUAL, 500000000, 500000000.01", "VIP, 2000000000, 2000000000.01",
            "BUSINESS, 5000000000, 5000000000.01" })
    void withdraw_is_limited_by_customer_type(String type, String atLimit, String overLimit) throws Exception {
        long account = createAccount(createCustomer(type), HIGH_ACCOUNT_LIMIT);
        deposit(account, "20000000000").andExpect(status().isCreated());

        expectOverTypeLimit(withdraw(account, overLimit));
        assertThat(balanceOf(account)).isEqualByComparingTo("20000000000");
        assertThat(transactionCount(account)).isEqualTo(1);

        withdraw(account, atLimit).andExpect(status().isCreated());
    }

    @Test
    void lower_account_limit_still_applies() throws Exception {
        long account = createAccount(createCustomer("VIP"), "1000000");
        deposit(account, "10000000").andExpect(status().isCreated());

        withdraw(account, "1000000.01").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.EXCEEDS_TRANSACTION_LIMIT));
        withdraw(account, "1000000").andExpect(status().isCreated());
    }

    @Test
    void deposit_is_not_limited() throws Exception {
        long account = createAccount(createCustomer("INDIVIDUAL"), "1000");

        deposit(account, "900000000").andExpect(status().isCreated());
    }

    @Test
    void transfer_is_limited_by_type_of_sender_only() throws Exception {
        long individual = createAccount(createCustomer("INDIVIDUAL"), HIGH_ACCOUNT_LIMIT);
        long business = createAccount(createCustomer("BUSINESS"), HIGH_ACCOUNT_LIMIT);
        deposit(individual, "3000000000").andExpect(status().isCreated());
        deposit(business, "3000000000").andExpect(status().isCreated());

        expectOverTypeLimit(transfer(individual, business, "500000000.01"));
        assertThat(balanceOf(individual)).isEqualByComparingTo("3000000000");
        assertThat(balanceOf(business)).isEqualByComparingTo("3000000000");

        transfer(business, individual, "1000000000").andExpect(status().isCreated());
        assertThat(balanceOf(individual)).isEqualByComparingTo("4000000000");
        assertThat(balanceOf(business)).isEqualByComparingTo("1999500000"); // phí 0,05%
    }

    @Test
    void new_customer_type_applies_to_next_transaction() throws Exception {
        Customer customer = createCustomer("INDIVIDUAL");
        long account = createAccount(customer, HIGH_ACCOUNT_LIMIT);
        deposit(account, "5000000000").andExpect(status().isCreated());

        expectOverTypeLimit(withdraw(account, "1000000000"));
        changeType(customer, "VIP").andExpect(status().isOk());
        withdraw(account, "1000000000").andExpect(status().isCreated());
        changeType(customer, "INDIVIDUAL").andExpect(status().isOk());
        expectOverTypeLimit(withdraw(account, "1000000000"));
    }

    @Test
    void new_type_limit_applies_to_next_transaction() throws Exception {
        long account = createAccount(createCustomer("INDIVIDUAL"), HIGH_ACCOUNT_LIMIT);
        deposit(account, "10000000").andExpect(status().isCreated());

        withdraw(account, "2000000").andExpect(status().isCreated());
        setTypeLimit("INDIVIDUAL", "1000000");
        expectOverTypeLimit(withdraw(account, "2000000"));
    }

    @Test
    void maintenance_fee_is_still_charged() throws Exception {
        long account = createAccount(createCustomer("INDIVIDUAL"), "1000000");
        deposit(account, "1000000").andExpect(status().isCreated());

        assertThat(transactionService.chargeMaintenanceFee(account, new BigDecimal("10000"))).isTrue();
        assertThat(balanceOf(account)).isEqualByComparingTo("990000");
    }

    private static void expectOverTypeLimit(ResultActions result) throws Exception {
        result.andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.EXCEEDS_CUSTOMER_TYPE_LIMIT));
    }

    private Customer createCustomer(String type) throws Exception {
        int seq = SEQ.incrementAndGet();
        String created = postJson("/customers", """
                {"fullName": "Limit %1$d", "cccd": "097%1$09d", "phone": "08%1$08d", "email": "limit%1$d@example.com",
                 "provinceCode": "79", "customerTypeCode": "%2$s"}""".formatted(seq, type))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new Customer(JsonPath.<Number>read(created, "$.id").longValue(), JsonPath.read(created, "$.cusNo"),
                seq);
    }

    private ResultActions changeType(Customer customer, String type) throws Exception {
        return mockMvc.perform(put("/customers/{id}", customer.id()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"fullName": "Limit %1$d", "phone": "08%1$08d", "email": "limit%1$d@example.com",
                         "provinceCode": "79", "customerTypeCode": "%2$s"}""".formatted(customer.seq(), type)));
    }

    private long createAccount(Customer customer, String limit) throws Exception {
        String created = postJson("/accounts", """
                {"cusNo": "%s", "transactionLimit": %s}""".formatted(customer.cusNo(), limit))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(created, "$.id").longValue();
    }

    private ResultActions deposit(long accountId, String amount) throws Exception {
        return postJson("/transactions/deposit", cashBody(accountId, amount));
    }

    private ResultActions withdraw(long accountId, String amount) throws Exception {
        return postJson("/transactions/withdraw", cashBody(accountId, amount));
    }

    private ResultActions transfer(long fromId, long toId, String amount) throws Exception {
        return postJson("/transactions/transfer", """
                {"fromAccountId": %d, "toAccountId": %d, "amount": %s, "location": "Quầy"}"""
                .formatted(fromId, toId, amount));
    }

    private static String cashBody(long accountId, String amount) {
        return """
                {"accountId": %d, "amount": %s, "location": "Quầy"}""".formatted(accountId, amount);
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private BigDecimal balanceOf(long accountId) {
        return jdbcTemplate.queryForObject("SELECT balance FROM accounts WHERE id = ?", BigDecimal.class, accountId);
    }

    private int transactionCount(long accountId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM transaction WHERE account_id = ?", Integer.class,
                accountId);
    }

    private void setTypeLimit(String code, String limit) {
        jdbcTemplate.update("UPDATE customer_types SET transaction_limit = ? WHERE code = ?", new BigDecimal(limit),
                code);
    }
}
