package com.site.corebanking.schedule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.site.corebanking.AdminMockMvcConfig;
import com.site.corebanking.schedule.handlers.MaintenanceFeeJob;

/** Tự gọi job vì cron bị tắt trong cấu hình test. Mức phí mặc định 10.000. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AdminMockMvcConfig.class)
class MaintenanceFeeJobTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MaintenanceFeeJob job;

    @Test
    void charges_each_account_once_per_month_even_when_two_jobs_run_together() throws Exception {
        long account = createAccount("50000");

        CyclicBarrier start = new CyclicBarrier(2);
        Callable<Void> run = () -> {
            start.await();
            job.run();
            return null;
        };
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (Future<Void> result : pool.invokeAll(List.of(run, run))) {
                result.get();
            }
        }

        assertThat(balanceOf(account)).isEqualByComparingTo("40000");
        mockMvc.perform(get("/transactions").param("accountId", String.valueOf(account))
                .param("transactionType", "MAINTENANCE_FEE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].amount").value(10000.0))
                .andExpect(jsonPath("$.items[0].fee").value(0.0));
    }

    @Test
    void skips_accounts_without_enough_balance_and_still_charges_the_rest() throws Exception {
        long poor = createAccount("9999");
        long rich = createAccount("10000");

        job.run();

        assertThat(balanceOf(poor)).isEqualByComparingTo("9999");
        assertThat(balanceOf(rich)).isEqualByComparingTo("0");
    }

    private long createAccount(String balance) throws Exception {
        long unique = ThreadLocalRandom.current().nextLong(100_000_000L);
        String customer = postJson("/customers", """
                {"fullName": "Nguyen Van A", "cccd": "0793%08d", "phone": "03%08d", "email": "m%d@example.com",
                 "provinceCode": "79", "customerTypeCode": "INDIVIDUAL"}""".formatted(unique, unique, unique));
        String account = postJson("/accounts", """
                {"cusNo": "%s", "transactionLimit": 1000000}""".formatted(JsonPath.<String>read(customer, "$.cusNo")));
        long accountId = JsonPath.<Number>read(account, "$.id").longValue();
        postJson("/transactions/deposit", """
                {"accountId": %d, "amount": %s, "location": "Quầy"}""".formatted(accountId, balance));
        return accountId;
    }

    private String postJson(String path, String body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
    }

    private BigDecimal balanceOf(long account) throws Exception {
        String json = mockMvc.perform(get("/accounts/{id}", account)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new BigDecimal(JsonPath.read(json, "$.balance").toString());
    }
}
