package com.site.corebanking.auth.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.repositories.AdminRepository;
import com.site.corebanking.core.security.AccessTokenIssuer;
import com.site.corebanking.core.services.RedisAsideService;
import com.site.corebanking.payment.constants.MessageErrorTransaction;

/**
 * Đi qua filter chain thật với token thật, khác các API test khác (mặc định có
 * sẵn quyền ADMIN).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {

    private static final AtomicInteger SEQ = new AtomicInteger(ThreadLocalRandom.current().nextInt(10_000_000));
    private static final String PASSWORD = "Matkhau123";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private SecretKey jwtSigningKey;
    @Autowired
    private AdminRepository adminRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    /** Không để test đọc/ghi vào Redis thật đang chạy trên máy. */
    @MockitoBean
    private RedisAsideService redisTemplateService;
    private final Map<String, Object> fakeCache = new ConcurrentHashMap<>();

    private record Customer(long id, String cusNo, String cccd, String phone, String username) {
    }

    @BeforeEach
    void setUpFakeCache() {
        when(redisTemplateService.getOrLoad(anyString(), any(), any(), any())).thenAnswer(call -> {
            Supplier<?> loader = call.getArgument(3);
            return fakeCache.computeIfAbsent(call.getArgument(0), key -> loader.get());
        });
        doAnswer(call -> {
            fakeCache.remove(call.<String>getArgument(0));
            return null;
        }).when(redisTemplateService).delete(anyString());
    }

    @Test
    void register_then_login_returns_working_access_token() throws Exception {
        Customer customer = createCustomer();

        register(customer).andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(customer.username()))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.cusNo").value(customer.cusNo()));

        // Username không phân biệt hoa thường
        String tokens = body(login(customer.username().toUpperCase(), PASSWORD).andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900)));

        mockMvc.perform(bearer(get("/auth/me"), accessToken(tokens))).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(customer.username()))
                .andExpect(jsonPath("$.cusNo").value(customer.cusNo()))
                .andExpect(jsonPath("$.fullName").value("Nguyen Van A"));
    }

    @Test
    void each_customer_sees_their_own_profile() throws Exception {
        for (Customer customer : List.of(registeredCustomer(), registeredCustomer())) {
            String token = accessToken(body(login(customer.username(), PASSWORD)));
            mockMvc.perform(bearer(get("/auth/me"), token)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value(customer.username()))
                    .andExpect(jsonPath("$.cusNo").value(customer.cusNo()));
        }
    }

    @Test
    void customer_sees_new_name_right_after_admin_update() throws Exception {
        Customer customer = registeredCustomer();
        String token = accessToken(body(login(customer.username(), PASSWORD)));
        mockMvc.perform(bearer(get("/auth/me"), token)).andExpect(jsonPath("$.fullName").value("Nguyen Van A"));

        mockMvc.perform(bearer(json(put("/customers/{id}", customer.id()), """
                {"fullName": "Nguyen Van B", "phone": "%s", "email": "%s@example.com",
                 "provinceCode": "79", "customerTypeCode": "INDIVIDUAL"}"""
                .formatted(customer.phone(), customer.username())), adminToken())).andExpect(status().isOk());

        mockMvc.perform(bearer(get("/auth/me"), token)).andExpect(jsonPath("$.fullName").value("Nguyen Van B"));
    }

    @Test
    void deleting_customer_clears_their_cached_profile() throws Exception {
        Customer customer = registeredCustomer();
        String token = accessToken(body(login(customer.username(), PASSWORD)));
        mockMvc.perform(bearer(get("/auth/me"), token)).andExpect(status().isOk());
        assertThat(fakeCache).containsKey("profile:user:" + customer.cusNo());

        mockMvc.perform(bearer(delete("/customers/{id}", customer.id()), adminToken()))
                .andExpect(status().isNoContent());

        assertThat(fakeCache).doesNotContainKey("profile:user:" + customer.cusNo());
    }

    @Test
    void customer_and_admin_cannot_use_each_others_profile_api() throws Exception {
        Customer customer = registeredCustomer();
        String token = accessToken(body(login(customer.username(), PASSWORD)));

        mockMvc.perform(bearer(get("/auth/admin/me"), token)).andExpect(status().isForbidden());
        mockMvc.perform(bearer(get("/auth/me"), adminToken())).andExpect(status().isForbidden());
    }

    @Test
    void secrets_are_only_stored_hashed() throws Exception {
        Customer customer = registeredCustomer();
        String refreshToken = refreshToken(body(login(customer.username(), PASSWORD)));

        assertThat(jdbcTemplate.queryForObject("select password_hash from users where username = ?", String.class,
                customer.username())).startsWith("{bcrypt}");
        assertThat(jdbcTemplate.queryForObject("select refresh_token from user_devices where user_id = ?",
                String.class, customer.cusNo())).hasSize(64).isNotEqualTo(refreshToken);
    }

    @Test
    void register_rejects_wrong_customer_info_duplicates_and_weak_password() throws Exception {
        Customer customer = createCustomer();

        registerAs(customer.cusNo(), "000000000000", customer.phone(), customer.username(), PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.CUSTOMER_INFO_MISMATCH));
        registerAs(customer.cusNo(), customer.cccd(), "0900000000", customer.username(), PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.CUSTOMER_INFO_MISMATCH));
        registerAs("000000000000", customer.cccd(), customer.phone(), customer.username(), PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.CUSTOMER_INFO_MISMATCH));
        for (String weak : List.of("abc12", "matkhaudai", "1234567890", "Mậtkhẩu123")) {
            registerAs(customer.cusNo(), customer.cccd(), customer.phone(), customer.username(), weak)
                    .andExpect(status().isBadRequest());
        }

        register(customer).andExpect(status().isCreated());
        registerAs(customer.cusNo(), customer.cccd(), customer.phone(), "other." + customer.username(), PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.CUSTOMER_ALREADY_REGISTERED));

        Customer another = createCustomer();
        registerAs(another.cusNo(), another.cccd(), another.phone(), customer.username().toUpperCase(), PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.USERNAME_EXISTS));
    }

    @Test
    void login_failure_does_not_reveal_whether_username_exists() throws Exception {
        Customer customer = registeredCustomer();

        login(customer.username(), "Saimatkhau1").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.INVALID_CREDENTIALS));
        login("khong.ton.tai", PASSWORD).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.INVALID_CREDENTIALS));
        // Vượt 72 byte của bcrypt: vẫn là sai mật khẩu, không phải 500
        login(customer.username(), "ậ".repeat(72)).andExpect(status().isUnauthorized());
    }

    @Test
    void missing_invalid_or_expired_access_token_returns_401_in_common_error_format() throws Exception {
        Customer customer = registeredCustomer();
        String valid = accessToken(body(login(customer.username(), PASSWORD)));
        String tampered = valid.substring(0, valid.lastIndexOf('.') + 1) + "AAAA";

        expectUnauthorized(get("/customers"));
        expectUnauthorized(get("/khong-ton-tai"));
        expectUnauthorized(bearer(get("/auth/me"), "abc"));
        expectUnauthorized(bearer(get("/auth/me"), tampered));
        expectUnauthorized(bearer(get("/auth/admin/me"), expiredAdminToken()));
    }

    @Test
    void access_token_must_be_signed_with_hs512() throws Exception {
        String token = adminToken();
        String header = new String(Base64.getUrlDecoder().decode(token.substring(0, token.indexOf('.'))),
                StandardCharsets.UTF_8);
        assertThat(JsonPath.<String>read(header, "$.alg")).isEqualTo("HS512");

        SecretKey sameKey = new SecretKeySpec(jwtSigningKey.getEncoded(), "HmacSHA256");
        JwtEncoder hs256 = NimbusJwtEncoder.withSecretKey(sameKey).algorithm(MacAlgorithm.HS256).build();
        Instant now = Instant.now();
        expectUnauthorized(
                bearer(get("/auth/admin/me"), adminTokenFrom(hs256, now, now.plusSeconds(900), sessionId(token))));
        mockMvc.perform(
                bearer(get("/auth/admin/me"), adminTokenFrom(jwtEncoder, now, now.plusSeconds(900), sessionId(token))))
                .andExpect(status().isOk());
    }

    @Test
    void expired_access_token_in_header_does_not_block_login_and_refresh() throws Exception {
        Customer customer = registeredCustomer();
        String expired = expiredAdminToken();

        String tokens = body(mockMvc.perform(bearer(json(post("/auth/login"), """
                {"username": "%s", "password": "%s", "osType": "WEB"}""".formatted(customer.username(), PASSWORD)),
                expired)).andExpect(status().isOk()));
        mockMvc.perform(bearer(json(post("/auth/refresh"), """
                {"refreshToken": "%s"}""".formatted(refreshToken(tokens))), expired)).andExpect(status().isOk());
    }

    @Test
    void user_cannot_call_admin_apis() throws Exception {
        Customer customer = registeredCustomer();
        String token = accessToken(body(login(customer.username(), PASSWORD)));

        for (String url : List.of("/customers", "/accounts", "/accounts/1/status-history",
                "/statistics/total-account-transaction-by-tier", "/statistics/total-customer-by-province")) {
            mockMvc.perform(bearer(get(url), token)).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.message").value(MessageResponseCommon.RESPONSE_FORBIDDEN))
                    .andExpect(jsonPath("$.path").value(url));
        }
        mockMvc.perform(bearer(json(post("/accounts"), "{}"), token)).andExpect(status().isForbidden());
        mockMvc.perform(bearer(json(put("/accounts/1"), "{}"), token)).andExpect(status().isForbidden());
        mockMvc.perform(bearer(delete("/accounts/1"), token)).andExpect(status().isForbidden());
        mockMvc.perform(bearer(get("/provinces"), token)).andExpect(status().isOk());
    }

    @Test
    void user_only_reads_own_accounts_and_transactions() throws Exception {
        Customer mine = registeredCustomer();
        Customer other = registeredCustomer();
        long myAccount = openAccount(mine);
        long otherAccount = openAccount(other);
        long myTransaction = deposit(myAccount);
        long otherTransaction = deposit(otherAccount);
        String token = accessToken(body(login(mine.username(), PASSWORD)));

        expectOnlyItem(get("/transactions"), token, myTransaction);
        mockMvc.perform(bearer(get("/accounts/{id}", myAccount), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.cusNo").value(mine.cusNo()));
        mockMvc.perform(bearer(get("/transactions/{id}", myTransaction), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(myAccount));

        // Dữ liệu của người khác: xem theo id thì 404, lọc theo người khác thì danh
        // sách rỗng
        mockMvc.perform(bearer(get("/accounts/{id}", otherAccount), token)).andExpect(status().isNotFound());
        mockMvc.perform(bearer(get("/transactions/{id}", otherTransaction), token)).andExpect(status().isNotFound());
        mockMvc.perform(bearer(get("/transactions").param("accountId", String.valueOf(otherAccount)), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));

        // ADMIN vẫn xem được của mọi khách hàng
        mockMvc.perform(bearer(get("/accounts/{id}", otherAccount), adminToken())).andExpect(status().isOk());
        mockMvc.perform(bearer(get("/transactions/{id}", otherTransaction), adminToken())).andExpect(status().isOk());
    }

    @Test
    void user_only_deposits_and_withdraws_on_own_account() throws Exception {
        Customer mine = registeredCustomer();
        long myAccount = openAccount(mine);
        long otherAccount = openAccount(registeredCustomer());
        deposit(otherAccount);
        String token = accessToken(body(login(mine.username(), PASSWORD)));

        mockMvc.perform(bearer(cash("deposit", myAccount), token)).andExpect(status().isCreated());
        mockMvc.perform(bearer(cash("deposit", myAccount), token)).andExpect(status().isCreated());
        mockMvc.perform(bearer(cash("withdraw", myAccount), token)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.fee").value(0.1));
        mockMvc.perform(bearer(get("/accounts/{id}", myAccount), token)).andExpect(jsonPath("$.balance").value(99.9));

        for (String action : List.of("deposit", "withdraw")) {
            mockMvc.perform(bearer(cash(action, otherAccount), token)).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value(MessageErrorTransaction.ACCOUNT_NOT_FOUND));
        }
        mockMvc.perform(bearer(get("/accounts/{id}", otherAccount), adminToken()))
                .andExpect(jsonPath("$.balance").value(100.0));
    }

    @Test
    void user_only_transfers_from_own_account() throws Exception {
        Customer mine = registeredCustomer();
        Customer other = registeredCustomer();
        long myAccount = openAccount(mine);
        long otherAccount = openAccount(other);
        deposit(myAccount);
        deposit(otherAccount);
        String token = accessToken(body(login(mine.username(), PASSWORD)));
        String otherToken = accessToken(body(login(other.username(), PASSWORD)));

        // Lấy tiền từ tài khoản của người khác: 404 và số dư không đổi
        mockMvc.perform(bearer(transfer(otherAccount, myAccount), token)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.SOURCE_ACCOUNT_NOT_FOUND));
        mockMvc.perform(bearer(get("/accounts/{id}", otherAccount), otherToken))
                .andExpect(jsonPath("$.balance").value(100.0));

        String created = body(mockMvc.perform(bearer(transfer(myAccount, otherAccount), token))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.fromAccountId").value(myAccount)));
        mockMvc.perform(bearer(get("/accounts/{id}", otherAccount), otherToken))
                .andExpect(jsonPath("$.balance").value(110.0));

        // Bên nhận xem tiền vào qua lịch sử giao dịch, không xem được lệnh của bên
        // chuyển
        long transferId = JsonPath.<Number>read(created, "$.id").longValue();
        mockMvc.perform(bearer(get("/transactions/transfer/{id}", transferId), token)).andExpect(status().isOk());
        mockMvc.perform(bearer(get("/transactions/transfer/{id}", transferId), otherToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(bearer(get("/transactions/transfer/{id}", transferId), adminToken()))
                .andExpect(status().isOk());
    }

    @Test
    void admin_cannot_use_customer_lock() throws Exception {
        String body = """
                {"reason": "Nghi ngờ gian lận"}""";
        mockMvc.perform(bearer(json(post("/accounts/1/lock"), body), adminToken())).andExpect(status().isForbidden());
        mockMvc.perform(bearer(json(post("/accounts/1/unlock"), body), adminToken())).andExpect(status().isForbidden());
    }

    @Test
    void admin_login_gives_access_to_admin_apis() throws Exception {
        String token = adminToken();

        mockMvc.perform(bearer(get("/customers"), token)).andExpect(status().isOk());
        mockMvc.perform(bearer(get("/khong-ton-tai"), token)).andExpect(status().isNotFound());
        mockMvc.perform(bearer(get("/auth/admin/me"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.cusNo").doesNotExist());
        adminLogin("admin", "Saimatkhau1").andExpect(status().isUnauthorized());

        // Tài khoản khách hàng không đăng nhập được ở cửa admin
        Customer customer = registeredCustomer();
        adminLogin(customer.username(), PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void locking_admin_takes_effect_immediately() throws Exception {
        AdminEntity admin = new AdminEntity();
        admin.setUsername("admin.lock" + SEQ.incrementAndGet());
        admin.setPasswordHash(passwordEncoder.encode(PASSWORD));
        adminRepository.save(admin);
        String tokens = body(adminLogin(admin.getUsername(), PASSWORD).andExpect(status().isOk()));
        String token = accessToken(tokens);
        mockMvc.perform(bearer(get("/customers"), token)).andExpect(status().isOk());

        String profileKey = "profile:admin:" + admin.getUsername();
        mockMvc.perform(bearer(get("/auth/admin/me"), token)).andExpect(status().isOk());
        assertThat(fakeCache).containsKey(profileKey);

        mockMvc.perform(bearer(post("/admins/{username}/lock", admin.getUsername()), adminToken()))
                .andExpect(status().isNoContent());
        assertThat(fakeCache).doesNotContainKey(profileKey);

        expectUnauthorized(bearer(get("/customers"), token));
        adminRefresh(refreshToken(tokens)).andExpect(status().isUnauthorized());
        adminLogin(admin.getUsername(), PASSWORD).andExpect(status().isUnauthorized());

        // Mở khóa: xoá profile cũ, đăng nhập lại được, phiên cũ không sống lại
        fakeCache.put(profileKey, "profile cũ");
        mockMvc.perform(bearer(post("/admins/{username}/unlock", admin.getUsername()), adminToken()))
                .andExpect(status().isNoContent());
        assertThat(fakeCache).doesNotContainKey(profileKey);
        expectUnauthorized(bearer(get("/customers"), token));
        adminLogin(admin.getUsername(), PASSWORD).andExpect(status().isOk());
    }

    @Test
    void admin_lock_rejects_self_unknown_admin_and_customers() throws Exception {
        mockMvc.perform(bearer(post("/admins/{username}/lock", "ADMIN"), adminToken()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.CANNOT_LOCK_SELF));
        mockMvc.perform(bearer(post("/admins/{username}/lock", "khong.ton.tai"), adminToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.ADMIN_NOT_FOUND));

        String userToken = accessToken(body(login(registeredCustomer().username(), PASSWORD)));
        mockMvc.perform(bearer(post("/admins/{username}/lock", "admin"), userToken)).andExpect(status().isForbidden());
        mockMvc.perform(bearer(post("/admins/{username}/unlock", "admin"), userToken)).andExpect(status().isForbidden());
    }

    @Test
    void admin_locking_account_ends_all_sessions_of_its_customer() throws Exception {
        Customer customer = registeredCustomer();
        long account = openAccount(customer);
        String phone = body(login(customer.username(), PASSWORD));
        String laptop = body(login(customer.username(), PASSWORD));
        String other = accessToken(body(login(registeredCustomer().username(), PASSWORD)));
        for (String token : List.of(accessToken(phone), accessToken(laptop), other)) {
            mockMvc.perform(bearer(get("/auth/me"), token)).andExpect(status().isOk());
        }

        // Chỉ đổi hạn mức thì không đăng xuất
        updateAccount(account, "ACTIVE");
        mockMvc.perform(bearer(get("/auth/me"), accessToken(phone))).andExpect(status().isOk());

        String profileKey = "profile:user:" + customer.cusNo();
        assertThat(fakeCache).containsKey(profileKey);

        updateAccount(account, "LOCKED");
        assertThat(fakeCache).doesNotContainKey(profileKey);
        expectUnauthorized(bearer(get("/auth/me"), accessToken(phone)));
        expectUnauthorized(bearer(get("/auth/me"), accessToken(laptop)));
        refresh(refreshToken(phone)).andExpect(status().isUnauthorized());
        mockMvc.perform(bearer(get("/auth/me"), other)).andExpect(status().isOk());

        // Vẫn đăng nhập lại để xem được, nhưng không giao dịch được
        String again = accessToken(body(login(customer.username(), PASSWORD).andExpect(status().isOk())));
        mockMvc.perform(bearer(cash("deposit", account), again)).andExpect(status().isUnprocessableContent());

        // Mở khóa: xoá profile nhưng không đăng xuất
        mockMvc.perform(bearer(get("/auth/me"), again)).andExpect(status().isOk());
        assertThat(fakeCache).containsKey(profileKey);
        updateAccount(account, "ACTIVE");
        assertThat(fakeCache).doesNotContainKey(profileKey);
        mockMvc.perform(bearer(get("/auth/me"), again)).andExpect(status().isOk());
    }

    private void updateAccount(long account, String accountStatus) throws Exception {
        mockMvc.perform(bearer(json(put("/accounts/{id}", account), """
                {"transactionLimit": 2000, "accountStatus": "%s", "statusReason": "Nghi ngờ gian lận"}"""
                .formatted(accountStatus)), adminToken())).andExpect(status().isOk());
    }

    @Test
    void admin_refresh_rotates_token_and_is_separate_from_user_refresh() throws Exception {
        String first = refreshToken(adminTokens());

        refresh(first).andExpect(status().isUnauthorized());
        String refreshed = body(adminRefresh(first).andExpect(status().isOk()));
        mockMvc.perform(bearer(get("/customers"), accessToken(refreshed))).andExpect(status().isOk());
        adminRefresh(first).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.INVALID_REFRESH_TOKEN));
        adminRefresh(refreshToken(refreshed)).andExpect(status().isOk());

        Customer customer = registeredCustomer();
        adminRefresh(refreshToken(body(login(customer.username(), PASSWORD)))).andExpect(status().isUnauthorized());
    }

    @Test
    void admin_refresh_token_is_stored_hashed_in_admin_devices() throws Exception {
        String tokens = adminTokens();

        Map<String, Object> device = jdbcTemplate.queryForMap(
                "select os_type, refresh_token from admin_devices where id = ?",
                Long.valueOf(sessionId(accessToken(tokens))));

        assertThat(device.get("os_type")).isEqualTo("WEB");
        assertThat((String) device.get("refresh_token")).hasSize(64).isNotEqualTo(refreshToken(tokens));
        mockMvc.perform(json(post("/auth/admin/login"), """
                {"username": "admin", "password": "Admin12345"}""")).andExpect(status().isBadRequest());
    }

    @Test
    void admin_session_ends_at_fixed_deadline_after_login() throws Exception {
        String tokens = adminTokens();
        jdbcTemplate.update("update admin_devices set created_at = ? where id = ?",
                LocalDateTime.now().minusHours(12).minusMinutes(1), Long.valueOf(sessionId(accessToken(tokens))));

        adminRefresh(refreshToken(tokens)).andExpect(status().isUnauthorized());
    }

    @Test
    void admin_logout_ends_only_the_current_session_immediately() throws Exception {
        String office = adminTokens();
        String home = adminTokens();

        mockMvc.perform(bearer(post("/auth/admin/logout"), accessToken(office))).andExpect(status().isNoContent());

        expectUnauthorized(bearer(get("/customers"), accessToken(office)));
        adminRefresh(refreshToken(office)).andExpect(status().isUnauthorized());
        mockMvc.perform(bearer(get("/customers"), accessToken(home))).andExpect(status().isOk());
    }

    @Test
    void user_and_admin_cannot_use_each_others_logout() throws Exception {
        Customer customer = registeredCustomer();
        String userToken = accessToken(body(login(customer.username(), PASSWORD)));

        mockMvc.perform(bearer(post("/auth/admin/logout"), userToken)).andExpect(status().isForbidden());
        mockMvc.perform(bearer(post("/auth/logout"), adminToken())).andExpect(status().isForbidden());
    }

    @Test
    void admin_token_without_session_id_is_rejected() throws Exception {
        Instant now = Instant.now();
        expectUnauthorized(bearer(get("/customers"), adminTokenFrom(jwtEncoder, now, now.plusSeconds(900), null)));
    }

    /** Token phát trước khi có claim cusNo: phải bị từ chối, không được xem dữ liệu của mọi khách hàng. */
    @Test
    void user_token_without_cus_no_is_rejected() throws Exception {
        Customer customer = registeredCustomer();
        String token = accessToken(body(login(customer.username(), PASSWORD)));
        Instant now = Instant.now();
        String oldToken = jwtEncoder.encode(JwtEncoderParameters.from(JwtClaimsSet.builder()
                .issuer(AccessTokenIssuer.ISSUER)
                .subject(customer.username())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .claim(AccessTokenIssuer.CLAIM_ROLE, "USER")
                .claim(AccessTokenIssuer.CLAIM_SESSION_ID, sessionId(token))
                .build())).getTokenValue();

        mockMvc.perform(bearer(get("/transactions"), oldToken)).andExpect(status().isUnauthorized());
        mockMvc.perform(bearer(get("/auth/me"), oldToken)).andExpect(status().isUnauthorized());
    }

    @Test
    void refresh_rotates_refresh_token() throws Exception {
        Customer customer = registeredCustomer();
        String first = refreshToken(body(login(customer.username(), PASSWORD)));

        String refreshed = body(refresh(first).andExpect(status().isOk()));
        assertThat(refreshToken(refreshed)).isNotEqualTo(first);
        mockMvc.perform(bearer(get("/auth/me"), accessToken(refreshed))).andExpect(status().isOk());

        refresh(first).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(MessageErrorAuth.INVALID_REFRESH_TOKEN));
        refresh(refreshToken(refreshed)).andExpect(status().isOk());
    }

    @Test
    void same_refresh_token_used_concurrently_succeeds_only_once() throws Exception {
        Customer customer = registeredCustomer();
        String refreshToken = refreshToken(body(login(customer.username(), PASSWORD)));

        Callable<Integer> call = () -> refresh(refreshToken).andReturn().getResponse().getStatus();
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> result : executor.invokeAll(List.of(call, call, call, call, call, call, call, call))) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnly(200, 401).containsOnlyOnce(200);
    }

    @Test
    void session_ends_at_fixed_deadline_after_login() throws Exception {
        Customer customer = registeredCustomer();
        String refreshToken = refreshToken(body(login(customer.username(), PASSWORD)));

        jdbcTemplate.update("update user_devices set created_at = ? where user_id = ?",
                LocalDateTime.now().minusDays(7).minusMinutes(1), customer.cusNo());

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void logout_ends_only_the_current_session_immediately() throws Exception {
        Customer customer = registeredCustomer();
        String phone = body(login(customer.username(), PASSWORD));
        String laptop = body(login(customer.username(), PASSWORD));

        mockMvc.perform(bearer(post("/auth/logout"), accessToken(phone))).andExpect(status().isNoContent());

        expectUnauthorized(bearer(get("/auth/me"), accessToken(phone)));
        refresh(refreshToken(phone)).andExpect(status().isUnauthorized());
        mockMvc.perform(bearer(get("/auth/me"), accessToken(laptop))).andExpect(status().isOk());
    }

    @Test
    void deleting_customer_ends_their_sessions() throws Exception {
        Customer customer = registeredCustomer();
        String tokens = body(login(customer.username(), PASSWORD));
        // Gọi 1 lần để phiên đã nằm trong cache trước khi xoá
        mockMvc.perform(bearer(get("/auth/me"), accessToken(tokens))).andExpect(status().isOk());

        mockMvc.perform(bearer(delete("/customers/{id}", customer.id()), adminToken()))
                .andExpect(status().isNoContent());

        expectUnauthorized(bearer(get("/auth/me"), accessToken(tokens)));
        refresh(refreshToken(tokens)).andExpect(status().isUnauthorized());
        login(customer.username(), PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void docs_and_health_are_public() throws Exception {
        for (String group : List.of("user", "admin")) {
            mockMvc.perform(get("/v3/api-docs/{group}", group)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
        }
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void swagger_separates_user_and_admin_apis() throws Exception {
        assertThat(documentedApis("user")).containsExactlyInAnyOrder("POST /auth/register", "POST /auth/login",
                "POST /auth/refresh", "POST /auth/logout", "GET /auth/me", "GET /provinces",
                "GET /accounts/{id}", "POST /accounts/{id}/lock", "POST /accounts/{id}/unlock",
                "GET /transactions", "GET /transactions/{id}", "POST /transactions/deposit",
                "POST /transactions/withdraw", "POST /transactions/transfer", "GET /transactions/transfer/{id}");
        assertThat(documentedApis("admin"))
                .contains("POST /auth/admin/login", "POST /auth/admin/refresh", "POST /auth/admin/logout",
                        "GET /auth/admin/me", "GET /provinces", "GET /customers", "GET /accounts", "POST /accounts",
                        "GET /transactions", "POST /transactions/deposit", "POST /transactions/withdraw",
                        "POST /transactions/transfer", "GET /reports/financial/export")
                .doesNotContain("POST /auth/register", "POST /auth/login", "POST /auth/refresh", "POST /auth/logout",
                        "GET /auth/me", "POST /accounts/{id}/lock", "POST /accounts/{id}/unlock");
    }

    /** Dạng "GET /accounts". */
    private Set<String> documentedApis(String group) throws Exception {
        String docs = body(mockMvc.perform(get("/v3/api-docs/{group}", group)).andExpect(status().isOk()));
        Set<String> apis = new HashSet<>();
        JsonPath.<Map<String, Map<String, Object>>>read(docs, "$.paths").forEach((path, methods) -> methods.keySet()
                .forEach(method -> apis.add(method.toUpperCase() + " " + path)));
        return apis;
    }

    private void expectOnlyItem(MockHttpServletRequestBuilder request, String token, long id) throws Exception {
        mockMvc.perform(bearer(request, token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id));
    }

    private long openAccount(Customer customer) throws Exception {
        return createdId(json(post("/accounts"), """
                {"cusNo": "%s", "transactionLimit": 1000}""".formatted(customer.cusNo())));
    }

    private long deposit(long accountId) throws Exception {
        return createdId(cash("deposit", accountId));
    }

    /** action: deposit hoặc withdraw. */
    private static MockHttpServletRequestBuilder cash(String action, long accountId) {
        return json(post("/transactions/" + action), """
                {"accountId": %d, "amount": 100, "location": "HCM"}""".formatted(accountId));
    }

    private static MockHttpServletRequestBuilder transfer(long fromAccountId, long toAccountId) {
        return json(post("/transactions/transfer"), """
                {"fromAccountId": %d, "toAccountId": %d, "amount": 10, "location": "Mobile banking"}"""
                .formatted(fromAccountId, toAccountId));
    }

    private long createdId(MockHttpServletRequestBuilder request) throws Exception {
        String created = body(mockMvc.perform(bearer(request, adminToken())).andExpect(status().isCreated()));
        return JsonPath.<Number>read(created, "$.id").longValue();
    }

    private void expectUnauthorized(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value(MessageResponseCommon.RESPONSE_UNAUTHORIZED))
                .andExpect(jsonPath("$.path").isNotEmpty());
    }

    private Customer registeredCustomer() throws Exception {
        Customer customer = createCustomer();
        register(customer).andExpect(status().isCreated());
        return customer;
    }

    private Customer createCustomer() throws Exception {
        int seq = SEQ.incrementAndGet();
        String cccd = "0792%08d".formatted(seq);
        String phone = "07%08d".formatted(seq);
        String created = body(mockMvc.perform(bearer(json(post("/customers"), """
                {"fullName": "Nguyen Van A", "cccd": "%s", "phone": "%s", "email": "auth%d@example.com",
                 "provinceCode": "79", "customerTypeCode": "INDIVIDUAL"}""".formatted(cccd, phone, seq)), adminToken()))
                .andExpect(status().isOk()));
        return new Customer(JsonPath.<Number>read(created, "$.id").longValue(), JsonPath.read(created, "$.cusNo"),
                cccd, phone, "user" + seq);
    }

    private ResultActions register(Customer customer) throws Exception {
        return registerAs(customer.cusNo(), customer.cccd(), customer.phone(), customer.username(), PASSWORD);
    }

    private ResultActions registerAs(String cusNo, String cccd, String phone, String username, String password)
            throws Exception {
        return mockMvc.perform(json(post("/auth/register"), """
                {"cusNo": "%s", "cccd": "%s", "phone": "%s", "username": "%s", "password": "%s"}"""
                .formatted(cusNo, cccd, phone, username, password)));
    }

    private ResultActions login(String username, String password) throws Exception {
        return mockMvc.perform(json(post("/auth/login"), """
                {"username": "%s", "password": "%s", "osType": "ANDROID"}""".formatted(username, password)));
    }

    private ResultActions adminLogin(String username, String password) throws Exception {
        return mockMvc.perform(json(post("/auth/admin/login"), """
                {"username": "%s", "password": "%s", "osType": "WEB"}""".formatted(username, password)));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(json(post("/auth/refresh"), """
                {"refreshToken": "%s"}""".formatted(refreshToken)));
    }

    private ResultActions adminRefresh(String refreshToken) throws Exception {
        return mockMvc.perform(json(post("/auth/admin/refresh"), """
                {"refreshToken": "%s"}""".formatted(refreshToken)));
    }

    /** Tài khoản lấy từ app.auth.admin-* trong cấu hình test. */
    private String adminTokens() throws Exception {
        return body(adminLogin("admin", "Admin12345").andExpect(status().isOk()));
    }

    private String adminToken() throws Exception {
        return accessToken(adminTokens());
    }

    private String expiredAdminToken() throws Exception {
        Instant now = Instant.now();
        return adminTokenFrom(jwtEncoder, now.minusSeconds(3600), now.minusSeconds(1800), sessionId(adminToken()));
    }

    private static String adminTokenFrom(JwtEncoder encoder, Instant issuedAt, Instant expiresAt, String sessionId) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(AccessTokenIssuer.ISSUER)
                .subject("admin")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim(AccessTokenIssuer.CLAIM_ROLE, "ADMIN");
        if (sessionId != null) {
            claims.claim(AccessTokenIssuer.CLAIM_SESSION_ID, sessionId);
        }
        return encoder.encode(JwtEncoderParameters.from(claims.build())).getTokenValue();
    }

    private static String sessionId(String accessToken) {
        String payload = new String(Base64.getUrlDecoder().decode(accessToken.split("\\.")[1]), StandardCharsets.UTF_8);
        return JsonPath.read(payload, "$." + AccessTokenIssuer.CLAIM_SESSION_ID);
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    private static String accessToken(String tokens) {
        return JsonPath.read(tokens, "$.accessToken");
    }

    private static String refreshToken(String tokens) {
        return JsonPath.read(tokens, "$.refreshToken");
    }
}
