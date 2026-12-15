package com.site.corebanking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.site.corebanking.account.constants.MessageErrorAccount;
import com.site.corebanking.account.constants.MessageErrorCustomer;
import com.site.corebanking.payment.constants.MessageErrorTransaction;

/**
 * Chạy thật qua HTTP -> service -> H2 (schema từ Flyway): kiểm tra status code,
 * khóa dòng và rollback.
 * Dữ liệu được commit thật (không rollback) nên mỗi test tự tạo khách hàng /
 * tài khoản riêng.
 * <p>
 * Các test đồng thời cho 4 tài khoản giao dịch cùng lúc từ nhiều thread. Thứ tự
 * chạy giữa các thread không cố định, nên test không đoán lệnh nào thắng mà
 * kiểm tra những bất biến nghiệp vụ luôn phải đúng: không lệnh nào trả 5xx, lệnh
 * bị từ chối trả đúng status + thông điệp; số dư khớp số dư test tự tính lại từ
 * các lệnh 2xx; lịch sử bút toán replay ra đúng số dư, không lúc nào âm, phí
 * đúng biểu phí; mỗi lệnh thành công có đúng bút toán của nó, lệnh bị từ chối
 * không để lại bút toán nào; tổng tiền = tiền nạp - tiền rút - phí.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AdminMockMvcConfig.class)
class AccountTransactionApiTest {

    private static final AtomicInteger PHONE_SEQ = new AtomicInteger(ThreadLocalRandom.current().nextInt(10_000_000));
    private static final int ACCOUNT_COUNT = 4;
    private static final long UNKNOWN_ACCOUNT_ID = 999_999_999L;
    private static final BigDecimal WITHDRAW_FEE_RATE = new BigDecimal("0.001");
    private static final BigDecimal TRANSFER_FEE_RATE = new BigDecimal("0.0005");
    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    @Autowired
    private MockMvc mockMvc;

    @Test
    void account_lifecycle_and_money_movement() throws Exception {
        String cusNo = createCustomer();

        String created = postJson("/accounts", """
                {"cusNo": "%s", "transactionLimit": 1000000}""".formatted(cusNo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.cusNo").value(cusNo))
                .andReturn().getResponse().getContentAsString();
        long source = id(created);
        assertThat(decimal(created, "$.balance")).isEqualByComparingTo("0");
        long destination = createAccount(cusNo, "1000000");

        deposit(source, "500000").andExpect(status().isCreated())
                .andExpect(jsonPath("$.transactionType").value("DEPOSIT"));

        // Vượt hạn mức 1.000.000 / giao dịch
        withdraw(source, "1000000.01").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.EXCEEDS_TRANSACTION_LIMIT));
        // Trong hạn mức nhưng số dư không đủ cho amount + phí
        withdraw(source, "500000").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.INSUFFICIENT_BALANCE));

        withdraw(source, "100000").andExpect(status().isCreated())
                .andExpect(jsonPath("$.fee").value(100.0));

        // Chuyển 200.000 + phí 100: 2 bút toán được ghi ngay trong request
        long transfer = id(transfer(source, destination, "200000")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fee").value(100.0))
                .andExpect(jsonPath("$.outgoingTransactionId").isNumber())
                .andExpect(jsonPath("$.incomingTransactionId").isNumber())
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(get("/transactions/transfer/{id}", transfer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(200000.0));

        // 500.000 - (100.000 + 100) - (200.000 + 100)
        assertThat(balanceOf(source)).isEqualByComparingTo("199800.00");
        assertThat(balanceOf(destination)).isEqualByComparingTo("200000.00");
        // Số dư 199.800 không đủ cho 199.800 + phí: không ghi bút toán nào
        transfer(source, destination, "199800").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.INSUFFICIENT_BALANCE));

        // Lịch sử mới nhất trước, lỗi 422 ở trên không để lại bút toán nào
        mockMvc.perform(get("/transactions").param("accountId", String.valueOf(source)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].transactionType").value("TRANSFER_OUT"))
                .andExpect(jsonPath("$.items[2].transactionType").value("DEPOSIT"));
        mockMvc.perform(get("/transactions").param("accountId", String.valueOf(source))
                .param("transactionType", "WITHDRAW"))
                .andExpect(jsonPath("$.items.length()").value(1));

        mockMvc.perform(get("/accounts").param("cusNo", cusNo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(destination));

        // Đóng tài khoản còn tiền -> 422; khóa tài khoản -> không giao dịch được
        mockMvc.perform(delete("/accounts/{id}", source).param("reason", "Dong tai khoan")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorAccount.CLOSE_NON_ZERO_BALANCE));
        putJson("/accounts/" + source, """
                {"transactionLimit": 2000000, "accountStatus": "LOCKED", "statusReason": "Nghi ngo gian lan"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountStatus").value("LOCKED"));
        deposit(source, "1").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.ACCOUNT_NOT_ACTIVE));
    }

    @Test
    void transfer_to_locked_destination_is_rejected_and_moves_no_money() throws Exception {
        String cusNo = createCustomer();
        long source = createAccount(cusNo, "1000000");
        long destination = createAccount(cusNo, "1000000");
        deposit(source, "1000").andExpect(status().isCreated());
        putJson("/accounts/" + destination, """
                {"transactionLimit": 1000000, "accountStatus": "LOCKED", "statusReason": "Nghi ngo gian lan"}""")
                .andExpect(status().isOk());

        transfer(source, destination, "500").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_ACTIVE));

        assertThat(balanceOf(source)).isEqualByComparingTo("1000");
        mockMvc.perform(get("/transactions").param("accountId", String.valueOf(source)))
                .andExpect(jsonPath("$.items.length()").value(1)); // chỉ có DEPOSIT
    }

    @Test
    void customer_soft_delete() throws Exception {
        String customer = createCustomerJson();
        long customerId = id(customer);
        String cusNo = cusNo(customer);
        String cccd = JsonPath.read(customer, "$.cccd");
        long account = createAccount(cusNo, "1000");
        deposit(account, "10").andExpect(status().isCreated());

        // Còn tài khoản chưa đóng -> 422
        mockMvc.perform(delete("/customers/{id}", customerId)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorCustomer.HAS_OPEN_ACCOUNTS));

        withdraw(account, "9.99").andExpect(status().isCreated()); // 9.99 + phí 0.01 -> số dư 0
        mockMvc.perform(delete("/accounts/{id}", account).param("reason", "Dong tai khoan")).andExpect(status().isNoContent());
        mockMvc.perform(delete("/customers/{id}", customerId)).andExpect(status().isNoContent());

        // Đã xóa: ẩn khỏi mọi API khách hàng, không mở thêm tài khoản được
        mockMvc.perform(get("/customers/{id}", customerId)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/customers/{id}", customerId)).andExpect(status().isNotFound());
        mockMvc.perform(get("/customers").param("cusNo", cusNo)).andExpect(jsonPath("$.items.length()").value(0));
        putJson("/customers/" + customerId, """
                {"fullName": "X", "phone": "0900000000", "email": "x@example.com", "provinceCode": "79",
                 "customerTypeCode": "INDIVIDUAL"}""")
                .andExpect(status().isNotFound());
        postJson("/accounts", "{\"cusNo\": \"%s\", \"transactionLimit\": 10}".formatted(cusNo))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(MessageErrorCustomer.NOT_FOUND_CUS_NO));

        // Dữ liệu vẫn còn: tài khoản đã đóng tra cứu được, CCCD vẫn bị giữ (không tạo
        // hồ sơ thứ hai)
        mockMvc.perform(get("/accounts/{id}", account)).andExpect(status().isOk())
                .andExpect(jsonPath("$.cusNo").value(cusNo));
        postJson("/customers", """
                {"fullName": "Again", "cccd": "%s", "phone": "0399999999", "email": "again-%s@example.com",
                 "provinceCode": "79", "customerTypeCode": "INDIVIDUAL"}""".formatted(cccd, cccd))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorCustomer.INVALID_EXIST_CCCD));
    }

    @Test
    void close_empty_account_then_it_is_frozen() throws Exception {
        long account = createAccount(createCustomer(), "1000");

        mockMvc.perform(delete("/accounts/{id}", account).param("reason", "Dong tai khoan")).andExpect(status().isNoContent());
        mockMvc.perform(delete("/accounts/{id}", account).param("reason", "Dong tai khoan")).andExpect(status().isNoContent());

        mockMvc.perform(get("/accounts/{id}", account)).andExpect(jsonPath("$.accountStatus").value("CLOSED"));
        putJson("/accounts/" + account, """
                {"transactionLimit": 1000, "accountStatus": "ACTIVE", "statusReason": "Mo lai"}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(MessageErrorAccount.ACCOUNT_CLOSED));
    }

    @Test
    void invalid_input_and_unknown_resources() throws Exception {
        long account = createAccount(createCustomer(), "1000");

        postJson("/accounts", "{\"cusNo\": \"791234567890\"}").andExpect(status().isBadRequest());
        postJson("/accounts", "{\"cusNo\": \"79123456789\", \"transactionLimit\": 10}") // 11 chữ số
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/accounts").param("cusNo", "79123456789")).andExpect(status().isBadRequest());
        postJson("/accounts", "{\"cusNo\": \"000000000000\", \"transactionLimit\": 10}")
                .andExpect(status().isNotFound());
        deposit(account, "-5").andExpect(status().isBadRequest());
        deposit(account, "1.001").andExpect(status().isBadRequest());
        postJson("/transactions/transfer", """
                {"fromAccountId": %d, "toAccountId": %d, "amount": 1, "location": "x"}""".formatted(account, account))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.SAME_ACCOUNT_TRANSFER));
        postJson("/transactions/transfer", """
                {"fromAccountId": %d, "toAccountId": 999999999, "amount": 1, "location": "x"}""".formatted(account))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_FOUND));

        mockMvc.perform(get("/accounts/abc")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/transactions/999999999")).andExpect(status().isNotFound());
        mockMvc.perform(get("/transactions/transfer/999999999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(MessageErrorTransaction.TRANSFER_NOT_FOUND));
        mockMvc.perform(get("/transactions").param("minAmount", "10").param("maxAmount", "1"))
                .andExpect(status().isBadRequest());

        // Giao dịch bất biến: không có sửa / xóa
        mockMvc.perform(delete("/transactions/1")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void customer_search_combines_filters_and_pages_newest_first() throws Exception {
        // 5 khách hàng mang chung 1 mã riêng của lần chạy, để lọc ra đúng 5 người này giữa dữ liệu của các test
        // khác. Chẵn ở Hà Nội (01, NORTH), lẻ ở TP.HCM (79, SOUTH)
        String tag = "Search" + PHONE_SEQ.incrementAndGet() + "x";
        List<String> customers = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            customers.add(createCustomerJson(tag + " " + i, i % 2 == 0 ? "01" : "79"));
        }
        List<Long> newestFirst = customers.stream().map(AccountTransactionApiTest::id)
                .sorted(Comparator.reverseOrder()).toList();
        String keyword = tag.toLowerCase();

        // Phân trang theo id giảm dần: không trùng, không sót; quá trang cuối thì trang rỗng, tổng số vẫn đúng
        String page1 = searchCustomers("keyword", keyword, "page", "1", "size", "2");
        assertThat(ids(page1)).containsExactly(newestFirst.get(0), newestFirst.get(1));
        assertThat((Integer) JsonPath.read(page1, "$.totalElements")).isEqualTo(5);
        assertThat((Integer) JsonPath.read(page1, "$.totalPages")).isEqualTo(3);
        assertThat(ids(searchCustomers("keyword", keyword, "page", "2", "size", "2")))
                .containsExactly(newestFirst.get(2), newestFirst.get(3));
        assertThat(ids(searchCustomers("keyword", keyword, "page", "3", "size", "2")))
                .containsExactly(newestFirst.get(4));
        String page4 = searchCustomers("keyword", keyword, "page", "4", "size", "2");
        assertThat(ids(page4)).isEmpty();
        assertThat((Integer) JsonPath.read(page4, "$.page")).isEqualTo(4);
        assertThat((Integer) JsonPath.read(page4, "$.totalElements")).isEqualTo(5);

        // Lọc theo vùng / tỉnh, kết hợp phân trang
        String south = searchCustomers("keyword", keyword, "region", "SOUTH", "page", "2", "size", "1");
        assertThat(provinceCodes(south)).containsExactly("79");
        assertThat((Integer) JsonPath.read(south, "$.totalElements")).isEqualTo(2);
        assertThat((Integer) JsonPath.read(south, "$.totalPages")).isEqualTo(2);
        assertThat(provinceCodes(searchCustomers("keyword", keyword, "provinceCode", "01")))
                .containsExactly("01", "01", "01");

        // keyword: bỏ khoảng trắng, không phân biệt hoa thường, tìm trong tên / email / số điện thoại; "%" là ký
        // tự thường, không phải wildcard; (tên LIKE OR email LIKE OR phone LIKE) AND region
        assertThat(names(searchCustomers("keyword", "  " + tag.toUpperCase() + " 3 "))).containsExactly(tag + " 3");
        assertThat(names(searchCustomers("keyword", JsonPath.read(customers.get(4), "$.email"))))
                .containsExactly(tag + " 4");
        assertThat(names(searchCustomers("keyword", JsonPath.read(customers.get(1), "$.phone"))))
                .containsExactly(tag + " 1");
        assertThat(ids(searchCustomers("keyword", keyword + "%"))).isEmpty();
        assertThat(names(searchCustomers("keyword", keyword, "region", "SOUTH")))
                .containsExactly(tag + " 3", tag + " 1");

        // Khoảng ngày tạo tính trọn ngày cuối
        LocalDate today = LocalDate.now();
        assertThat(ids(searchCustomers("keyword", keyword, "createdFrom", today.toString(), "createdTo",
                today.toString()))).hasSize(5);
        assertThat(ids(searchCustomers("keyword", keyword, "createdFrom", today.plusDays(1).toString()))).isEmpty();
        assertThat(ids(searchCustomers("keyword", keyword, "createdTo", today.minusDays(1).toString()))).isEmpty();

        // Mã khách hàng / CCCD so khớp chính xác
        assertThat(names(searchCustomers("cusNo", cusNo(customers.get(3)))))
                .containsExactly(tag + " 3");
        assertThat(names(searchCustomers("cccd", JsonPath.read(customers.get(2), "$.cccd"))))
                .containsExactly(tag + " 2");

        // Khách hàng đã xóa mềm không còn trong kết quả tìm kiếm
        mockMvc.perform(delete("/customers/{id}", newestFirst.get(0))).andExpect(status().isNoContent());
        assertThat(ids(searchCustomers("keyword", keyword)))
                .containsExactlyElementsOf(newestFirst.subList(1, 5));
    }

    // ---------------------------------------------------------------------------------------------------------
    // 4 tài khoản giao dịch đồng thời
    // ---------------------------------------------------------------------------------------------------------

    @Test
    void random_concurrent_traffic_keeps_every_balance_and_ledger_exact() throws Exception {
        long seed = System.nanoTime();
        System.out.println("random traffic seed = " + seed);
        String limit = "300000";
        List<Long> ids = openAccounts(limit);
        ExpectedBook book = new ExpectedBook(ids);
        // Vốn lệch nhau để tài khoản ít tiền hay bị từ chối vì thiếu số dư
        String[] funding = { "1000000", "500000", "100000", "10000" };
        for (int i = 0; i < ACCOUNT_COUNT; i++) {
            fund(book, ids.get(i), funding[i]);
        }

        // 800 lệnh từ 16 thread: nạp / rút / chuyển giữa 4 tài khoản, có lệnh vượt hạn mức và lệnh sai đầu vào
        List<Result> results = fire(randomTraffic(new Random(seed), ids, 800, 400_000, true), 16);

        assertNoServerErrors(results);
        BigDecimal transactionLimit = new BigDecimal(limit);
        results.forEach(result -> assertOutcome(result, transactionLimit));
        book.applyAll(results);
        Map<Long, List<Entry>> ledgers = assertLedgersMatch(book);
        assertEverySuccessIsBooked(results, ledgers);
        assertInsufficientBalanceIsReal(results, ledgers);
    }

    @Test
    void concurrent_debits_from_one_account_stop_exactly_when_the_balance_runs_out() throws Exception {
        List<Long> ids = openAccounts("1000");
        long source = ids.get(0);
        ExpectedBook book = new ExpectedBook(ids);
        fund(book, source, "1000");

        // 20 lệnh cùng lúc trên số dư 1.000: rút 200 (tốn 200,20) hoặc chuyển 200 sang B / C / D (tốn 200,10).
        // 4 lệnh bất kỳ tốn tối đa 800,80, 5 lệnh tốn ít nhất 1.000,50: đúng 4 lệnh thành công dù chạy theo thứ tự nào
        List<Op> ops = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            ops.add(i % ACCOUNT_COUNT == 0
                    ? Op.withdraw(source, "200")
                    : Op.transfer(source, ids.get(i % ACCOUNT_COUNT), "200"));
        }
        List<Result> results = fire(ops, ops.size());

        assertNoServerErrors(results);
        List<Result> succeeded = results.stream().filter(Result::succeeded).toList();
        assertThat(succeeded).hasSize(4).allSatisfy(AccountTransactionApiTest::assertSuccessBody);
        assertThat(results.stream().filter(result -> !result.succeeded()).toList())
                .hasSize(16)
                .allSatisfy(result -> assertRejected(result, 422, MessageErrorTransaction.INSUFFICIENT_BALANCE));

        book.applyAll(results);
        Map<Long, List<Entry>> ledgers = assertLedgersMatch(book);
        assertEverySuccessIsBooked(results, ledgers);
        assertInsufficientBalanceIsReal(results, ledgers);
    }

    @Test
    void transfers_in_all_twelve_directions_at_once_complete_without_deadlock() throws Exception {
        List<Long> ids = openAccounts("1000000");
        ExpectedBook book = new ExpectedBook(ids);
        for (long id : ids) {
            fund(book, id, "1000000");
        }

        // 12 chiều (A->B, B->A, ..., D->C) x 10 lượt: luôn có cặp ngược chiều khóa chéo nhau cùng lúc
        List<Op> ops = new ArrayList<>();
        for (int round = 0; round < 10; round++) {
            for (long from : ids) {
                for (long to : ids) {
                    if (from != to) {
                        ops.add(Op.transfer(from, to, "1000"));
                    }
                }
            }
        }
        Collections.shuffle(ops);
        List<Result> results = fire(ops, 24);

        assertNoServerErrors(results);
        assertThat(results).allSatisfy(result -> {
            assertThat(result.status()).as(describe(result)).isEqualTo(201);
            assertSuccessBody(result);
        });
        // Mỗi tài khoản gửi 30 và nhận 30 lệnh 1.000: chỉ mất 30 x phí 0,50
        for (long id : ids) {
            assertThat(balanceOf(id)).as("số dư tài khoản %d", id).isEqualByComparingTo("999985.00");
        }
        book.applyAll(results);
        assertEverySuccessIsBooked(results, assertLedgersMatch(book));
    }

    @Test
    void locking_an_account_during_traffic_freezes_it_and_leaves_the_others_untouched() throws Exception {
        String limit = "1000000";
        List<Long> ids = openAccounts(limit);
        long locked = ids.get(3);
        ExpectedBook book = new ExpectedBook(ids);
        for (long id : ids) {
            fund(book, id, "10000000");
        }

        // Lệnh tối đa 10.000 trên vốn 10 triệu: không lệnh nào thiếu số dư, chỉ việc khóa D mới làm lệnh thất bại
        List<Op> ops = randomTraffic(new Random(), ids, 600, 10_000, false);
        AtomicLong lockedAt = new AtomicLong();
        AtomicReference<BigDecimal> frozenBalance = new AtomicReference<>();
        List<Result> results = fire(ops, 16, ops.size() / 4, () -> {
            putJson("/accounts/" + locked, accountUpdateBody(limit, "LOCKED")).andExpect(status().isOk());
            lockedAt.set(System.nanoTime());
            frozenBalance.set(balanceOf(locked));
        });

        assertNoServerErrors(results);
        for (Result result : results) {
            if (!result.op().touches(locked)) {
                assertThat(result.status()).as(describe(result)).isEqualTo(201);
                assertSuccessBody(result);
            } else if (result.startedAt() > lockedAt.get()) {
                // Gửi sau khi lệnh khóa đã commit: chắc chắn bị từ chối
                assertRejected(result, 422, notActiveMessage(result.op(), locked));
            } else if (result.succeeded()) {
                assertSuccessBody(result);
            } else {
                assertRejected(result, 422, notActiveMessage(result.op(), locked));
            }
        }
        assertThat(balanceOf(locked)).as("số dư D không đổi sau khi khóa").isEqualByComparingTo(frozenBalance.get());

        List<Result> afterwards = new ArrayList<>();
        long other = ids.get(0);
        // Vẫn khóa: mọi chiều tiền vào / ra D đều bị từ chối
        assertRejected(execute(Op.deposit(locked, "1")), 422, MessageErrorTransaction.ACCOUNT_NOT_ACTIVE);
        assertRejected(execute(Op.withdraw(locked, "1")), 422, MessageErrorTransaction.ACCOUNT_NOT_ACTIVE);
        assertRejected(execute(Op.transfer(locked, other, "1")), 422,
                MessageErrorTransaction.SOURCE_ACCOUNT_NOT_ACTIVE);
        assertRejected(execute(Op.transfer(other, locked, "1")), 422,
                MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_ACTIVE);
        // Mở khóa: giao dịch lại được
        putJson("/accounts/" + locked, accountUpdateBody(limit, "ACTIVE")).andExpect(status().isOk());
        afterwards.add(execute(Op.deposit(locked, "1000")));
        afterwards.add(execute(Op.transfer(locked, other, "500")));
        assertThat(afterwards).allSatisfy(result -> assertThat(result.status()).as(describe(result)).isEqualTo(201));

        book.applyAll(results);
        book.applyAll(afterwards);
        Map<Long, List<Entry>> ledgers = assertLedgersMatch(book);
        assertEverySuccessIsBooked(results, ledgers);
        assertEverySuccessIsBooked(afterwards, ledgers);
    }

    /** Lặp lại vì kết quả đua khác nhau mỗi lần: lần thì lệnh đóng thắng, lần thì tiền vào thắng. */
    @RepeatedTest(5)
    void closing_an_account_while_money_arrives_never_strands_money_in_a_closed_account() throws Exception {
        List<Long> ids = openAccounts("1000000");
        long source = ids.get(0);
        List<Long> targets = ids.subList(1, ACCOUNT_COUNT);
        ExpectedBook book = new ExpectedBook(ids);
        fund(book, source, "1000000");

        // B, C, D số dư 0: mỗi tài khoản nhận cùng lúc 1 lệnh đóng, 3 lệnh chuyển từ A và 2 lệnh nạp
        List<Op> ops = new ArrayList<>();
        for (long target : targets) {
            ops.add(Op.close(target));
            for (int i = 0; i < 3; i++) {
                ops.add(Op.transfer(source, target, "100"));
            }
            for (int i = 0; i < 2; i++) {
                ops.add(Op.deposit(target, "50"));
            }
        }
        Collections.shuffle(ops);
        List<Result> results = fire(ops, ops.size());

        assertNoServerErrors(results);
        for (long target : targets) {
            Result close = results.stream()
                    .filter(result -> result.op().kind() == Kind.CLOSE && result.op().account() == target)
                    .findFirst().orElseThrow();
            List<Result> credits = results.stream()
                    .filter(result -> result.op().kind() != Kind.CLOSE && result.op().touches(target))
                    .toList();
            String status = JsonPath.read(getOk("/accounts/{id}", target), "$.accountStatus");

            if (close.status() == 204) {
                // Đóng trước mọi khoản tiền vào (số dư lúc đó = 0), nên mọi khoản tiền đến sau đều bị từ chối
                assertThat(status).as("tài khoản %d", target).isEqualTo("CLOSED");
                assertThat(credits).allSatisfy(result -> assertRejected(result, 422,
                        notActiveMessage(result.op(), target)));
            } else {
                // Có tiền vào trước lệnh đóng: không được đóng, tài khoản vẫn ACTIVE nên mọi khoản tiền vào đều được
                // ghi nhận
                assertRejected(close, 422, MessageErrorAccount.CLOSE_NON_ZERO_BALANCE);
                assertThat(status).as("tài khoản %d", target).isEqualTo("ACTIVE");
                assertThat(credits).allSatisfy(result -> {
                    assertThat(result.status()).as(describe(result)).isEqualTo(201);
                    assertSuccessBody(result);
                });
            }
        }
        book.applyAll(results);
        assertEverySuccessIsBooked(results, assertLedgersMatch(book));
    }

    private enum Kind {
        DEPOSIT, WITHDRAW, TRANSFER, CLOSE
    }

    /** 1 request gửi lên API. {@code target} chỉ dùng cho TRANSFER. */
    private record Op(Kind kind, long account, long target, BigDecimal amount) {

        static Op deposit(long account, String amount) {
            return new Op(Kind.DEPOSIT, account, 0, new BigDecimal(amount));
        }

        static Op withdraw(long account, String amount) {
            return new Op(Kind.WITHDRAW, account, 0, new BigDecimal(amount));
        }

        static Op transfer(long from, long to, String amount) {
            return new Op(Kind.TRANSFER, from, to, new BigDecimal(amount));
        }

        static Op close(long account) {
            return new Op(Kind.CLOSE, account, 0, BigDecimal.ZERO);
        }

        /** Phí theo biểu phí của đề: rút 0,1%, chuyển 0,05% (bên chuyển trả), nạp miễn phí; làm tròn HALF_UP. */
        BigDecimal fee() {
            return switch (kind) {
                case WITHDRAW -> feeOf(amount, WITHDRAW_FEE_RATE);
                case TRANSFER -> feeOf(amount, TRANSFER_FEE_RATE);
                default -> BigDecimal.ZERO;
            };
        }

        /** Số tiền bị trừ khỏi tài khoản nguồn nếu lệnh tiền ra thành công. */
        BigDecimal cost() {
            return amount.add(fee());
        }

        boolean touches(long accountId) {
            return account == accountId || (kind == Kind.TRANSFER && target == accountId);
        }
    }

    private record Result(Op op, int status, String body, long startedAt) {

        boolean succeeded() {
            return status / 100 == 2;
        }

        String message() {
            return JsonPath.read(body, "$.message");
        }
    }

    /** 1 bút toán trong lịch sử, kèm số dư tài khoản ngay sau bút toán đó (replay theo thứ tự id). */
    private record Entry(long id, String type, BigDecimal amount, BigDecimal fee, BigDecimal balanceAfter) {
    }

    /** Số dư và số bút toán kỳ vọng của từng tài khoản, test tự cộng dồn từ các lệnh nhận 2xx. */
    private static final class ExpectedBook {
        private final Map<Long, BigDecimal> balances = new LinkedHashMap<>();
        private final Map<Long, Integer> entryCounts = new HashMap<>();
        /** Tiền từ ngoài vào hệ thống (nạp). */
        private BigDecimal moneyIn = BigDecimal.ZERO;
        /** Tiền ra khỏi hệ thống (rút + mọi loại phí). */
        private BigDecimal moneyOut = BigDecimal.ZERO;

        ExpectedBook(List<Long> accountIds) {
            accountIds.forEach(id -> {
                balances.put(id, BigDecimal.ZERO);
                entryCounts.put(id, 0);
            });
        }

        void applyAll(List<Result> results) {
            results.stream().filter(Result::succeeded).map(Result::op).forEach(this::apply);
        }

        void apply(Op op) {
            switch (op.kind()) {
                case DEPOSIT -> {
                    book(op.account(), op.amount());
                    moneyIn = moneyIn.add(op.amount());
                }
                case WITHDRAW -> {
                    book(op.account(), op.cost().negate());
                    moneyOut = moneyOut.add(op.cost());
                }
                case TRANSFER -> {
                    book(op.account(), op.cost().negate());
                    book(op.target(), op.amount());
                    moneyOut = moneyOut.add(op.fee());
                }
                case CLOSE -> {
                    // Đóng tài khoản không ghi bút toán
                }
            }
        }

        private void book(long accountId, BigDecimal delta) {
            balances.merge(accountId, delta, BigDecimal::add);
            entryCounts.merge(accountId, 1, Integer::sum);
        }
    }

    /**
     * {@code count} lệnh ngẫu nhiên trên 4 tài khoản, số tiền từ 0,01 tới {@code maxAmount}: 20% nạp, 20% rút,
     * còn lại chuyển khoản. {@code withInvalidRequests}: 10% là lệnh sai (chuyển cho chính mình, chuyển tới tài
     * khoản không tồn tại, rút 0 đồng) lẫn vào giữa các lệnh hợp lệ.
     */
    private static List<Op> randomTraffic(Random random, List<Long> ids, int count, long maxAmount,
            boolean withInvalidRequests) {
        List<Op> ops = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            long account = ids.get(random.nextInt(ids.size()));
            BigDecimal amount = BigDecimal.valueOf(1 + random.nextLong(maxAmount * 100), 2);
            int dice = random.nextInt(withInvalidRequests ? 100 : 90);
            if (dice < 20) {
                ops.add(new Op(Kind.DEPOSIT, account, 0, amount));
            } else if (dice < 40) {
                ops.add(new Op(Kind.WITHDRAW, account, 0, amount));
            } else if (dice < 90) {
                long target;
                do {
                    target = ids.get(random.nextInt(ids.size()));
                } while (target == account);
                ops.add(new Op(Kind.TRANSFER, account, target, amount));
            } else if (dice < 94) {
                ops.add(new Op(Kind.TRANSFER, account, account, amount));
            } else if (dice < 97) {
                ops.add(new Op(Kind.TRANSFER, account, UNKNOWN_ACCOUNT_ID, amount));
            } else {
                ops.add(new Op(Kind.WITHDRAW, account, 0, new BigDecimal("0.00")));
            }
        }
        return ops;
    }

    private List<Result> fire(List<Op> ops, int threads) throws Exception {
        return fire(ops, threads, 0, null);
    }

    /**
     * Gửi mọi lệnh từ {@code threads} thread, tất cả xuất phát cùng 1 hiệu lệnh. Nếu có {@code midway}: chạy nó
     * trên thread test khi đã xong {@code midwayAfter} lệnh, trong lúc các lệnh còn lại vẫn đang chạy.
     * Lệnh nào treo quá {@link #TIMEOUT} (vd: deadlock) thì test fail.
     */
    private List<Result> fire(List<Op> ops, int threads, int midwayAfter, ThrowingRunnable midway)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch progress = new CountDownLatch(midwayAfter);
        try {
            List<Future<Result>> futures = new ArrayList<>();
            for (Op op : ops) {
                Callable<Result> task = () -> {
                    start.await();
                    try {
                        return execute(op);
                    } finally {
                        progress.countDown();
                    }
                };
                futures.add(pool.submit(task));
            }
            long deadline = System.nanoTime() + TIMEOUT.toNanos();
            start.countDown();
            if (midway != null) {
                assertThat(progress.await(TIMEOUT.toNanos(), TimeUnit.NANOSECONDS)).isTrue();
                midway.run();
            }

            List<Result> results = new ArrayList<>();
            for (Future<Result> future : futures) {
                results.add(future.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private Result execute(Op op) throws Exception {
        long startedAt = System.nanoTime();
        ResultActions actions = switch (op.kind()) {
            case DEPOSIT -> deposit(op.account(), op.amount().toPlainString());
            case WITHDRAW -> withdraw(op.account(), op.amount().toPlainString());
            case TRANSFER -> transfer(op.account(), op.target(), op.amount().toPlainString());
            case CLOSE -> mockMvc.perform(delete("/accounts/{id}", op.account()).param("reason", "Dong tai khoan"));
        };
        MockHttpServletResponse response = actions.andReturn().getResponse();
        return new Result(op, response.getStatus(), response.getContentAsString(), startedAt);
    }

    private static void assertNoServerErrors(List<Result> results) {
        assertThat(results).as("API không được trả 5xx khi tải đồng thời")
                .allSatisfy(result -> assertThat(result.status()).as(describe(result)).isLessThan(500));
    }

    /**
     * Kết quả của từng lệnh trong luồng ngẫu nhiên. Hạn mức không đổi trong lúc chạy nên lỗi đầu vào và vượt
     * hạn mức luôn đoán trước được; lệnh tiền ra trong hạn mức chỉ được thất bại vì thiếu số dư.
     */
    private static void assertOutcome(Result result, BigDecimal transactionLimit) {
        Op op = result.op();
        if (op.kind() == Kind.TRANSFER && op.account() == op.target()) {
            assertRejected(result, 400, MessageErrorTransaction.SAME_ACCOUNT_TRANSFER);
        } else if (op.kind() == Kind.TRANSFER && op.target() == UNKNOWN_ACCOUNT_ID) {
            assertRejected(result, 404, MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_FOUND);
        } else if (op.amount().signum() <= 0) {
            assertThat(result.status()).as(describe(result)).isEqualTo(400);
            assertThat(result.message()).as(describe(result)).startsWith("amount:");
        } else if (op.kind() == Kind.DEPOSIT) {
            assertThat(result.status()).as(describe(result)).isEqualTo(201);
        } else if (op.amount().compareTo(transactionLimit) > 0) {
            assertRejected(result, 422, MessageErrorTransaction.EXCEEDS_TRANSACTION_LIMIT);
        } else if (!result.succeeded()) {
            assertRejected(result, 422, MessageErrorTransaction.INSUFFICIENT_BALANCE);
        }
        if (result.succeeded()) {
            assertSuccessBody(result);
        }
    }

    /** Response 2xx phản ánh đúng lệnh đã gửi và phí theo biểu phí. */
    private static void assertSuccessBody(Result result) {
        Op op = result.op();
        String body = result.body();
        if (op.kind() == Kind.CLOSE) {
            assertThat(result.status()).as(describe(result)).isEqualTo(204);
            return;
        }
        assertThat(result.status()).as(describe(result)).isEqualTo(201);
        assertThat(decimal(body, "$.amount")).as(describe(result)).isEqualByComparingTo(op.amount());
        assertThat(decimal(body, "$.fee")).as(describe(result)).isEqualByComparingTo(op.fee());
        if (op.kind() == Kind.TRANSFER) {
            assertThat(id(body, "$.fromAccountId")).as(describe(result)).isEqualTo(op.account());
            assertThat(id(body, "$.toAccountId")).as(describe(result)).isEqualTo(op.target());
        } else {
            assertThat(id(body, "$.accountId")).as(describe(result)).isEqualTo(op.account());
            assertThat((String) JsonPath.read(body, "$.transactionType")).isEqualTo(op.kind().name());
        }
    }

    private static void assertRejected(Result result, int status, String message) {
        assertThat(result.status()).as(describe(result)).isEqualTo(status);
        assertThat(result.message()).as(describe(result)).isEqualTo(message);
    }

    /**
     * Đối chiếu sổ kỳ vọng với hệ thống: số dư, số bút toán, replay lịch sử, phí từng bút toán và tổng tiền.
     * Trả về lịch sử bút toán của từng tài khoản (tăng dần theo id) cho các bước kiểm tra sau.
     */
    private Map<Long, List<Entry>> assertLedgersMatch(ExpectedBook book) throws Exception {
        Map<Long, List<Entry>> ledgers = new HashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, BigDecimal> expected : book.balances.entrySet()) {
            long accountId = expected.getKey();
            BigDecimal balance = balanceOf(accountId);
            List<Entry> ledger = ledgerOf(accountId);

            assertThat(balance).as("số dư tài khoản %d", accountId).isEqualByComparingTo(expected.getValue());
            assertThat(ledger).as("số bút toán của tài khoản %d", accountId)
                    .hasSize(book.entryCounts.get(accountId));
            for (Entry entry : ledger) {
                assertThat(entry.fee()).as("phí bút toán %d", entry.id())
                        .isEqualByComparingTo(expectedFee(entry.type(), entry.amount()));
                // Bút toán của 1 tài khoản chỉ được ghi khi đang giữ khóa dòng của nó, nên thứ tự id là thứ tự
                // thật: số dư sau mỗi bút toán âm nghĩa là đã cho tiêu lố
                assertThat(entry.balanceAfter()).as("số dư tài khoản %d sau bút toán %d", accountId, entry.id())
                        .isNotNegative();
            }
            BigDecimal replayed = ledger.isEmpty() ? BigDecimal.ZERO : ledger.getLast().balanceAfter();
            assertThat(replayed).as("replay lịch sử tài khoản %d", accountId).isEqualByComparingTo(balance);

            ledgers.put(accountId, ledger);
            total = total.add(balance);
        }
        assertThat(total).as("tổng tiền 4 tài khoản = tiền nạp - tiền rút - phí")
                .isEqualByComparingTo(book.moneyIn.subtract(book.moneyOut));
        return ledgers;
    }

    /**
     * Mỗi lệnh 2xx có đúng bút toán của nó trong lịch sử (chuyển khoản: TRANSFER_OUT bên chuyển, TRANSFER_IN bên
     * nhận, và bản ghi transfer trỏ tới đúng 2 bút toán đó). Cùng với số bút toán khớp sổ kỳ vọng, nghĩa là lệnh
     * bị từ chối không để lại bút toán nào.
     */
    private void assertEverySuccessIsBooked(List<Result> results, Map<Long, List<Entry>> ledgers) throws Exception {
        for (Result result : results) {
            Op op = result.op();
            if (!result.succeeded() || op.kind() == Kind.CLOSE) {
                continue;
            }
            String body = result.body();
            if (op.kind() != Kind.TRANSFER) {
                assertBooked(ledgers, op.account(), id(body), op.kind().name(), op.amount(), op.fee());
                continue;
            }
            long outgoing = id(body, "$.outgoingTransactionId");
            long incoming = id(body, "$.incomingTransactionId");
            assertBooked(ledgers, op.account(), outgoing, "TRANSFER_OUT", op.amount(), op.fee());
            assertBooked(ledgers, op.target(), incoming, "TRANSFER_IN", op.amount(), BigDecimal.ZERO);

            String stored = getOk("/transactions/transfer/{id}", id(body));
            assertThat(id(stored, "$.fromAccountId")).isEqualTo(op.account());
            assertThat(id(stored, "$.toAccountId")).isEqualTo(op.target());
            assertThat(id(stored, "$.outgoingTransactionId")).isEqualTo(outgoing);
            assertThat(id(stored, "$.incomingTransactionId")).isEqualTo(incoming);
            assertThat(decimal(stored, "$.fee")).isEqualByComparingTo(op.fee());
        }
    }

    private static void assertBooked(Map<Long, List<Entry>> ledgers, long accountId, long transactionId,
            String type, BigDecimal amount, BigDecimal fee) {
        Entry entry = ledgers.get(accountId).stream()
                .filter(candidate -> candidate.id() == transactionId)
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Bút toán %d không có trong lịch sử tài khoản %d".formatted(transactionId, accountId)));
        assertThat(entry.type()).as("loại bút toán %d", transactionId).isEqualTo(type);
        assertThat(entry.amount()).as("số tiền bút toán %d", transactionId).isEqualByComparingTo(amount);
        assertThat(entry.fee()).as("phí bút toán %d", transactionId).isEqualByComparingTo(fee);
    }

    /**
     * Lệnh bị từ chối vì thiếu số dư phải thiếu thật: số dư lệnh đó nhìn thấy là số dư sau 1 bút toán nào đó trong
     * lịch sử, nên amount + phí của lệnh phải lớn hơn số dư thấp nhất từng có.
     */
    private static void assertInsufficientBalanceIsReal(List<Result> results, Map<Long, List<Entry>> ledgers) {
        for (Result result : results) {
            if (result.status() != 422 || !MessageErrorTransaction.INSUFFICIENT_BALANCE.equals(result.message())) {
                continue;
            }
            BigDecimal lowest = ledgers.get(result.op().account()).stream()
                    .map(Entry::balanceAfter)
                    .min(Comparator.naturalOrder())
                    .orElse(BigDecimal.ZERO);
            assertThat(result.op().cost()).as("%s bị từ chối dù số dư thấp nhất là %s", result.op(), lowest)
                    .isGreaterThan(lowest);
        }
    }

    private static String notActiveMessage(Op op, long inactiveAccount) {
        if (op.kind() != Kind.TRANSFER) {
            return MessageErrorTransaction.ACCOUNT_NOT_ACTIVE;
        }
        return op.account() == inactiveAccount
                ? MessageErrorTransaction.SOURCE_ACCOUNT_NOT_ACTIVE
                : MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_ACTIVE;
    }

    private static BigDecimal expectedFee(String type, BigDecimal amount) {
        return switch (type) {
            case "WITHDRAW" -> feeOf(amount, WITHDRAW_FEE_RATE);
            case "TRANSFER_OUT" -> feeOf(amount, TRANSFER_FEE_RATE);
            default -> BigDecimal.ZERO;
        };
    }

    private static BigDecimal feeOf(BigDecimal amount, BigDecimal rate) {
        return amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    /** 4 khách hàng, mỗi người 1 tài khoản ACTIVE số dư 0. */
    private List<Long> openAccounts(String transactionLimit) throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < ACCOUNT_COUNT; i++) {
            ids.add(createAccount(createCustomer(), transactionLimit));
        }
        return ids;
    }

    private void fund(ExpectedBook book, long accountId, String amount) throws Exception {
        Result result = execute(Op.deposit(accountId, amount));
        assertThat(result.status()).as(describe(result)).isEqualTo(201);
        book.apply(result.op());
    }

    /** Toàn bộ lịch sử bút toán (đọc hết các trang), tăng dần theo id, kèm số dư replay sau từng bút toán. */
    private List<Entry> ledgerOf(long accountId) throws Exception {
        List<Map<String, Object>> items = new ArrayList<>();
        int totalPages;
        int page = 1;
        do {
            String body = mockMvc.perform(get("/transactions")
                    .param("accountId", String.valueOf(accountId))
                    .param("size", "100")
                    .param("page", String.valueOf(page)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            List<Map<String, Object>> pageItems = JsonPath.read(body, "$.items");
            items.addAll(pageItems);
            totalPages = JsonPath.<Integer>read(body, "$.totalPages");
        } while (page++ < totalPages);

        items.sort(Comparator.comparingLong(item -> ((Number) item.get("id")).longValue()));
        List<Entry> ledger = new ArrayList<>();
        BigDecimal running = BigDecimal.ZERO;
        for (Map<String, Object> item : items) {
            String type = (String) item.get("transactionType");
            BigDecimal amount = decimal(item.get("amount"));
            BigDecimal fee = decimal(item.get("fee"));
            boolean credit = type.equals("DEPOSIT") || type.equals("TRANSFER_IN");
            running = (credit ? running.add(amount) : running.subtract(amount)).subtract(fee);
            ledger.add(new Entry(((Number) item.get("id")).longValue(), type, amount, fee, running));
        }
        return ledger;
    }

    private static String accountUpdateBody(String transactionLimit, String status) {
        return """
                {"transactionLimit": %s, "accountStatus": "%s", "statusReason": "Doi trang thai"}""".formatted(transactionLimit, status);
    }

    private static String describe(Result result) {
        return "%s -> %d %s".formatted(result.op(), result.status(), result.body());
    }

    /** Tạo khách hàng, trả về mã khách hàng (cusNo) để mở tài khoản. */
    private String createCustomer() throws Exception {
        return cusNo(createCustomerJson());
    }

    private String createCustomerJson() throws Exception {
        return createCustomerJson("Test customer", "79");
    }

    private String createCustomerJson(String fullName, String provinceCode) throws Exception {
        int seq = PHONE_SEQ.incrementAndGet();
        return postJson("/customers", """
                {"fullName": "%1$s", "cccd": "079%2$09d", "phone": "09%2$08d", "email": "it%3$d@example.com",
                 "provinceCode": "%4$s", "customerTypeCode": "INDIVIDUAL"}""".formatted(fullName, seq % 100_000_000, seq, provinceCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cusNo").value(matchesPattern("^" + provinceCode + "\\d{10}$")))
                .andReturn().getResponse().getContentAsString();
    }

    /** GET /customers với các cặp tham số (tên, giá trị), trả về body của trang kết quả. */
    private String searchCustomers(String... params) throws Exception {
        MockHttpServletRequestBuilder request = get("/customers");
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static List<Long> ids(String page) {
        List<Number> ids = JsonPath.read(page, "$.items[*].id");
        return ids.stream().map(Number::longValue).toList();
    }

    private static List<String> names(String page) {
        return JsonPath.read(page, "$.items[*].fullName");
    }

    private static List<String> provinceCodes(String page) {
        return JsonPath.read(page, "$.items[*].provinceCode");
    }

    private long createAccount(String cusNo, String limit) throws Exception {
        return id(postJson("/accounts", """
                {"cusNo": "%s", "transactionLimit": %s}""".formatted(cusNo, limit))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private ResultActions deposit(long accountId, String amount) throws Exception {
        return postJson("/transactions/deposit", cashBody(accountId, amount));
    }

    private ResultActions withdraw(long accountId, String amount) throws Exception {
        return postJson("/transactions/withdraw", cashBody(accountId, amount));
    }

    private ResultActions transfer(long fromAccountId, long toAccountId, String amount) throws Exception {
        return postJson("/transactions/transfer", """
                {"fromAccountId": %d, "toAccountId": %d, "amount": %s, "location": "Mobile banking"}"""
                .formatted(fromAccountId, toAccountId, amount));
    }

    private static String cashBody(long accountId, String amount) {
        return """
                {"accountId": %d, "amount": %s, "location": "ATM 12 Nguyen Hue"}""".formatted(accountId, amount);
    }

    private BigDecimal balanceOf(long accountId) throws Exception {
        return decimal(getOk("/accounts/{id}", accountId), "$.balance");
    }

    private String getOk(String url, Object... uriVariables) throws Exception {
        return mockMvc.perform(get(url, uriVariables))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions putJson(String url, String body) throws Exception {
        return mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String cusNo(String customerJson) {
        return JsonPath.read(customerJson, "$.cusNo");
    }

    private static long id(String json) {
        return id(json, "$.id");
    }

    private static long id(String json, String path) {
        return ((Number) JsonPath.read(json, path)).longValue();
    }

    private static BigDecimal decimal(String json, String path) {
        return decimal(JsonPath.read(json, path));
    }

    private static BigDecimal decimal(Object value) {
        return new BigDecimal(String.valueOf(value));
    }
}
