package com.site.corebanking.report.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.site.corebanking.core.enums.AccountTierEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.TransactionRepository;
import com.site.corebanking.core.repositories.view.DailyTransactionTotalView;
import com.site.corebanking.core.repositories.view.TierBalanceView;
import com.site.corebanking.report.constants.MessageErrorReport;
import com.site.corebanking.report.dto.query.FinancialReportQuery;
import com.site.corebanking.report.dto.responses.FinancialReportResponse;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TierBalance;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TrendPoint;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TypeSummary;
import com.site.corebanking.report.enums.ReportIntervalEnum;
import com.site.corebanking.report.services.impl.FinancialReportServiceImpl;

@ExtendWith(MockitoExtension.class)
class FinancialReportServiceTest {

    private static final BigDecimal MEDIUM_MIN = new BigDecimal("10000000");
    private static final BigDecimal HIGH_MIN = new BigDecimal("100000000");
    private static final List<String> CREDIT_TYPES = List.of("DEPOSIT", "TRANSFER_IN");

    // Thứ Tư 04/03/2026 -> thứ Ba 24/03/2026: tuần đầu và tuần cuối bị cắt
    private static final LocalDate FROM = LocalDate.of(2026, 3, 4);
    private static final LocalDate TO = LocalDate.of(2026, 3, 24);
    private static final LocalDateTime PERIOD_START = FROM.atStartOfDay();
    private static final LocalDateTime PERIOD_END = LocalDate.of(2026, 3, 25).atStartOfDay();

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private FinancialReportServiceImpl financialReportService;

    @Test
    void weekly_report_sums_flows_by_type_and_week_and_derives_opening_balance() {
        when(transactionRepository.sumByDayAndType(PERIOD_START, PERIOD_END)).thenReturn(List.of(
                daily("2026-03-04", TransactionTypeEnum.DEPOSIT, 2, "5000000", "0"),
                daily("2026-03-06", TransactionTypeEnum.WITHDRAW, 1, "1000000", "1000"),
                daily("2026-03-17", TransactionTypeEnum.TRANSFER_OUT, 1, "2000000", "1000"),
                daily("2026-03-17", TransactionTypeEnum.TRANSFER_IN, 1, "2000000", "0"),
                daily("2026-03-24", TransactionTypeEnum.WITHDRAW, 1, "500000", "500")));
        // DB không trả dòng cho hạng không có tài khoản (ở đây: MEDIUM)
        when(accountRepository.sumBalanceByTierAt(PERIOD_END, MEDIUM_MIN, HIGH_MIN, CREDIT_TYPES)).thenReturn(List.of(
                tierRow("HIGH", 1, "150000000"),
                tierRow("LOW", 3, "2502500")));

        FinancialReportResponse report = financialReportService
                .generate(new FinancialReportQuery(FROM, TO, ReportIntervalEnum.WEEK));

        assertThat(report.fromDate()).isEqualTo(FROM);
        assertThat(report.toDate()).isEqualTo(TO);
        assertThat(report.groupBy()).isEqualTo(ReportIntervalEnum.WEEK);

        // Giao dịch: chuyển khoản nội bộ tính cả tiền ra lẫn tiền vào, phí cộng riêng
        assertThat(report.transactions().transactionCount()).isEqualTo(6);
        assertThat(report.transactions().totalInflow()).isEqualByComparingTo("7000000");
        assertThat(report.transactions().totalOutflow()).isEqualByComparingTo("3500000");
        assertThat(report.transactions().totalFee()).isEqualByComparingTo("2500");
        assertThat(report.transactions().byType())
                .extracting(TypeSummary::transactionType, TypeSummary::transactionCount)
                .containsExactly(
                        tuple(TransactionTypeEnum.DEPOSIT, 2L),
                        tuple(TransactionTypeEnum.WITHDRAW, 2L),
                        tuple(TransactionTypeEnum.TRANSFER_IN, 1L),
                        tuple(TransactionTypeEnum.TRANSFER_OUT, 1L),
                        tuple(TransactionTypeEnum.MAINTENANCE_FEE, 0L));
        TypeSummary withdraw = report.transactions().byType().get(1);
        assertThat(withdraw.totalAmount()).isEqualByComparingTo("1500000");
        assertThat(withdraw.totalFee()).isEqualByComparingTo("1500");

        // Số dư: cuối kỳ = tổng các hạng, đầu kỳ = cuối kỳ - (vào - ra - phí) =
        // 152.502.500 - 3.497.500
        assertThat(report.balance().closingBalance()).isEqualByComparingTo("152502500");
        assertThat(report.balance().netChange()).isEqualByComparingTo("3497500");
        assertThat(report.balance().openingBalance()).isEqualByComparingTo("149005000");
        assertThat(report.balance().accountCount()).isEqualTo(4);
        assertThat(report.balance().tiers())
                .extracting(TierBalance::tier, TierBalance::accountCount)
                .containsExactly(
                        tuple(AccountTierEnum.LOW, 3L),
                        tuple(AccountTierEnum.MEDIUM, 0L),
                        tuple(AccountTierEnum.HIGH, 1L));
        assertThat(report.balance().tiers().get(1).totalBalance()).isEqualByComparingTo("0");
        assertThat(report.balance().tiers().get(1).maxBalance()).isEqualByComparingTo(HIGH_MIN);

        // Xu hướng: đủ 4 tuần (tuần 09-15/03 không có giao dịch), tuần đầu / cuối cắt
        // theo kỳ
        assertThat(report.trend())
                .extracting(TrendPoint::periodStart, TrendPoint::periodEnd, TrendPoint::transactionCount)
                .containsExactly(
                        tuple(date("2026-03-04"), date("2026-03-08"), 3L),
                        tuple(date("2026-03-09"), date("2026-03-15"), 0L),
                        tuple(date("2026-03-16"), date("2026-03-22"), 2L),
                        tuple(date("2026-03-23"), date("2026-03-24"), 1L));
        TrendPoint firstWeek = report.trend().get(0);
        assertThat(firstWeek.inflow()).isEqualByComparingTo("5000000");
        assertThat(firstWeek.outflow()).isEqualByComparingTo("1000000");
        assertThat(firstWeek.totalFee()).isEqualByComparingTo("1000");
        assertThat(firstWeek.netFlow()).isEqualByComparingTo("3999000");
        assertThat(report.trend().get(1).netFlow()).isEqualByComparingTo("0");
        assertThat(report.trend().get(2).netFlow()).isEqualByComparingTo("-1000"); // chuyển nội bộ: chỉ mất phí
        assertThat(report.trend().stream().map(TrendPoint::netFlow).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(report.balance().netChange());
    }

    @Test
    void monthly_trend_clips_first_and_last_month() {
        FinancialReportResponse report = financialReportService.generate(new FinancialReportQuery(
                date("2026-01-15"), date("2026-03-10"), ReportIntervalEnum.MONTH));

        assertThat(report.trend())
                .extracting(TrendPoint::periodStart, TrendPoint::periodEnd)
                .containsExactly(
                        tuple(date("2026-01-15"), date("2026-01-31")),
                        tuple(date("2026-02-01"), date("2026-02-28")),
                        tuple(date("2026-03-01"), date("2026-03-10")));
    }

    @Test
    void empty_period_defaults_to_daily_trend_and_lists_every_tier_and_type_with_zero() {
        FinancialReportResponse report = financialReportService.generate(new FinancialReportQuery(
                date("2026-02-27"), date("2026-03-02"), null));

        assertThat(report.groupBy()).isEqualTo(ReportIntervalEnum.DAY);
        assertThat(report.trend())
                .extracting(TrendPoint::periodStart)
                .containsExactly(date("2026-02-27"), date("2026-02-28"), date("2026-03-01"), date("2026-03-02"));
        assertThat(report.trend()).allSatisfy(point -> {
            assertThat(point.periodEnd()).isEqualTo(point.periodStart());
            assertThat(point.transactionCount()).isZero();
        });
        assertThat(report.transactions().byType()).hasSize(TransactionTypeEnum.values().length)
                .allSatisfy(type -> assertThat(type.transactionCount()).isZero());
        assertThat(report.balance().tiers()).hasSize(AccountTierEnum.values().length);
        assertThat(report.balance().openingBalance()).isEqualByComparingTo("0");
        assertThat(report.balance().closingBalance()).isEqualByComparingTo("0");
    }

    @Test
    void period_of_366_days_is_allowed() {
        FinancialReportResponse report = financialReportService.generate(new FinancialReportQuery(
                date("2028-01-01"), date("2028-12-31"), ReportIntervalEnum.MONTH)); // năm nhuận

        assertThat(report.trend()).hasSize(12);
    }

    @Test
    void period_longer_than_366_days_is_rejected() {
        assertThatThrownBy(() -> financialReportService.generate(new FinancialReportQuery(
                date("2026-01-01"), date("2027-01-02"), null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(MessageErrorReport.PERIOD_TOO_LONG);
        verifyNoInteractions(transactionRepository, accountRepository);
    }

    @Test
    void from_date_after_to_date_is_rejected() {
        assertThatThrownBy(() -> financialReportService.generate(new FinancialReportQuery(
                date("2026-03-02"), date("2026-03-01"), null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(MessageErrorReport.INVALID_DATE_RANGE);
        verifyNoInteractions(transactionRepository, accountRepository);
    }

    private static LocalDate date(String value) {
        return LocalDate.parse(value);
    }

    private static DailyTransactionTotalView daily(String day, TransactionTypeEnum type, long count, String amount,
            String fee) {
        return new DailyTransactionTotalView() {
            @Override
            public LocalDate getTransactionDate() {
                return date(day);
            }

            @Override
            public TransactionTypeEnum getTransactionType() {
                return type;
            }

            @Override
            public long getTransactionCount() {
                return count;
            }

            @Override
            public BigDecimal getTotalAmount() {
                return new BigDecimal(amount);
            }

            @Override
            public BigDecimal getTotalFee() {
                return new BigDecimal(fee);
            }
        };
    }

    private static TierBalanceView tierRow(String tier, long accountCount, String totalBalance) {
        return new TierBalanceView() {
            @Override
            public String getTier() {
                return tier;
            }

            @Override
            public long getAccountCount() {
                return accountCount;
            }

            @Override
            public BigDecimal getTotalBalance() {
                return new BigDecimal(totalBalance);
            }
        };
    }
}
