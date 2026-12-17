package com.site.corebanking.account.controllers;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.site.corebanking.account.constants.MessageErrorAccount;

/** Đăng nhập admin và user thật để kiểm tra người thực hiện được lấy từ access token. */
@SpringBootTest
@AutoConfigureMockMvc
class AccountStatusHistoryApiTest {

    @Autowired
    private MockMvc mockMvc;

    private String adminToken;
    private String username;
    private String userToken;
    private long accountId;

    @BeforeEach
    void setUp() throws Exception {
        String login = mockMvc.perform(post("/auth/admin/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"username": "admin", "password": "Admin12345", "osType": "WEB"}"""))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        adminToken = JsonPath.read(login, "$.accessToken");

        long unique = ThreadLocalRandom.current().nextLong(100_000_000L);
        String customer = send(post("/customers"), """
                {"fullName": "Nguyen Van A", "cccd": "0792%08d", "phone": "09%08d", "email": "h%d@example.com",
                 "provinceCode": "79", "customerTypeCode": "INDIVIDUAL"}""".formatted(unique, unique, unique))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String cusNo = JsonPath.read(customer, "$.cusNo");
        accountId = createAccount(cusNo);

        username = "user" + unique;
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"cusNo": "%s", "cccd": "0792%08d", "phone": "09%08d", "username": "%s", "password": "Matkhau123"}"""
                .formatted(cusNo, unique, unique, username))).andExpect(status().isCreated());
        userToken = loginUser();
    }

    private String loginUser() throws Exception {
        String userLogin = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"username": "%s", "password": "Matkhau123", "osType": "WEB"}""".formatted(username)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(userLogin, "$.accessToken");
    }

    @Test
    void records_every_status_change_newest_first() throws Exception {
        updateAccount("LOCKED", "Nghi ngờ gian lận").andExpect(status().isOk());
        updateAccount("ACTIVE", "Đã xác minh").andExpect(status().isOk());
        closeAccount("Khách hàng yêu cầu").andExpect(status().isNoContent());

        history()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items[0].oldStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.items[0].newStatus").value("CLOSED"))
                .andExpect(jsonPath("$.items[0].reason").value("Khách hàng yêu cầu"))
                .andExpect(jsonPath("$.items[0].accountId").value(accountId))
                .andExpect(jsonPath("$.items[0].changedByRole").value("ADMIN"))
                .andExpect(jsonPath("$.items[0].changedBy").value("admin"))
                .andExpect(jsonPath("$.items[0].changedAt").isNotEmpty())
                .andExpect(jsonPath("$.items[1].newStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.items[2].oldStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.items[2].newStatus").value("LOCKED"));
    }

    @Test
    void records_nothing_when_status_does_not_change() throws Exception {
        history().andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));

        updateAccount("ACTIVE", null).andExpect(status().isOk());
        history().andExpect(jsonPath("$.totalElements").value(0));

        closeAccount("Đóng").andExpect(status().isNoContent());
        closeAccount("Đóng lần 2").andExpect(status().isNoContent());
        history().andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void records_nothing_when_change_is_rejected() throws Exception {
        updateAccount("LOCKED", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorAccount.STATUS_REASON_REQUIRED));
        updateAccount("LOCKED", "x".repeat(256)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(startsWith("statusReason: ")));

        send(post("/transactions/deposit"), """
                {"accountId": %d, "amount": 100, "location": "HCM"}""".formatted(accountId))
                .andExpect(status().isCreated());
        closeAccount("Khách hàng yêu cầu").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorAccount.CLOSE_NON_ZERO_BALANCE));

        history().andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void close_requires_a_valid_reason() throws Exception {
        mockMvc.perform(asAdmin(delete("/accounts/{id}", accountId))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("reason: Reason is required"));
        closeAccount("  ").andExpect(status().isBadRequest());
        closeAccount("x".repeat(256)).andExpect(status().isBadRequest());

        mockMvc.perform(asAdmin(get("/accounts/{id}", accountId)))
                .andExpect(jsonPath("$.accountStatus").value("ACTIVE"));
    }

    @Test
    void history_tells_user_and_admin_apart() throws Exception {
        asUser("lock", accountId).andExpect(status().isOk()).andExpect(jsonPath("$.accountStatus").value("LOCKED"));
        asUser("unlock", accountId).andExpect(status().isOk()).andExpect(jsonPath("$.accountStatus").value("ACTIVE"));
        updateAccount("LOCKED", "Nghi ngờ gian lận").andExpect(status().isOk());

        history().andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items[0].changedByRole").value("ADMIN"))
                .andExpect(jsonPath("$.items[0].changedBy").value("admin"))
                .andExpect(jsonPath("$.items[1].changedByRole").value("USER"))
                .andExpect(jsonPath("$.items[1].changedBy").value(username))
                .andExpect(jsonPath("$.items[2].reason").value("Mất điện thoại"));
    }

    @Test
    void user_cannot_unlock_admin_lock() throws Exception {
        updateAccount("LOCKED", "Nghi ngờ gian lận").andExpect(status().isOk());

        // Admin khóa thì khách hàng bị đăng xuất, phải đăng nhập lại
        asUser("unlock", accountId).andExpect(status().isUnauthorized());
        userToken = loginUser();

        // Khóa thêm lần nữa không biến khóa của admin thành khóa của user
        asUser("lock", accountId).andExpect(status().isOk());
        asUser("unlock", accountId).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorAccount.LOCKED_BY_BANK));
        history().andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void admin_can_unlock_user_lock() throws Exception {
        asUser("lock", accountId).andExpect(status().isOk());

        updateAccount("ACTIVE", "Khách hàng đã xác minh").andExpect(status().isOk());
        history().andExpect(jsonPath("$.items[0].changedByRole").value("ADMIN"));
    }

    @Test
    void user_lock_is_limited_to_own_accounts() throws Exception {
        long unique = ThreadLocalRandom.current().nextLong(100_000_000L);
        String other = send(post("/customers"), """
                {"fullName": "Tran Thi B", "cccd": "0012%08d", "phone": "03%08d", "email": "o%d@example.com",
                 "provinceCode": "01", "customerTypeCode": "INDIVIDUAL"}""".formatted(unique, unique, unique))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long othersAccount = createAccount(JsonPath.read(other, "$.cusNo"));

        asUser("lock", othersAccount).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(MessageErrorAccount.NOT_FOUND_ID));
        mockMvc.perform(post("/accounts/{id}/lock", accountId).header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"reason": " "}""")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("reason: Reason is required"));
        history().andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void only_admin_can_read_history() throws Exception {
        mockMvc.perform(get("/accounts/{id}/status-history", accountId)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/accounts/{id}/status-history", accountId).with(user("customer").roles("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void history_of_unknown_account_is_not_found() throws Exception {
        mockMvc.perform(asAdmin(get("/accounts/{id}/status-history", 999_999_999L))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(MessageErrorAccount.NOT_FOUND_ID));
    }

    private long createAccount(String cusNo) throws Exception {
        String account = send(post("/accounts"), """
                {"cusNo": "%s", "transactionLimit": 1000}""".formatted(cusNo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(account, "$.id")).longValue();
    }

    private ResultActions asUser(String action, long account) throws Exception {
        return mockMvc.perform(post("/accounts/{id}/" + action, account)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"reason": "Mất điện thoại"}"""));
    }

    private ResultActions updateAccount(String status, String reason) throws Exception {
        return send(put("/accounts/{id}", accountId), """
                {"transactionLimit": 2000, "accountStatus": "%s", "statusReason": %s}"""
                .formatted(status, reason == null ? "null" : '"' + reason + '"'));
    }

    private ResultActions closeAccount(String reason) throws Exception {
        return mockMvc.perform(asAdmin(delete("/accounts/{id}", accountId).param("reason", reason)));
    }

    private ResultActions history() throws Exception {
        return mockMvc.perform(asAdmin(get("/accounts/{id}/status-history", accountId)));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return mockMvc.perform(asAdmin(request).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken);
    }
}
