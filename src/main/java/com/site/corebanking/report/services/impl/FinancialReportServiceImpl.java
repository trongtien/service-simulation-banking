package com.site.corebanking.report.services.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.core.enums.AccountTierEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.TransactionRepository;
import com.site.corebanking.core.repositories.view.DailyTransactionTotalView;
import com.site.corebanking.core.repositories.view.TierBalanceView;
import com.site.corebanking.core.utils.RangeValidator;
import com.site.corebanking.report.constants.MessageErrorReport;
import com.site.corebanking.report.dto.query.FinancialReportQuery;
import com.site.corebanking.report.dto.responses.FinancialReportResponse;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.BalanceSummary;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TierBalance;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TransactionSummary;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TrendPoint;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TypeSummary;
import com.site.corebanking.report.enums.ReportIntervalEnum;
import com.site.corebanking.report.services.FinancialReportService;

import lombok.RequiredArgsConstructor;

/**
 * 2 query gom nhóm trong DB, mỗi query trả về ít dòng dù kỳ có bao nhiêu giao
 * dịch:
 * tổng giao dịch theo (ngày, loại) trong kỳ, và số dư cuối kỳ theo hạng.
 * Service gom tiếp theo loại / chu kỳ
 * và suy ra số dư đầu kỳ = số dư cuối kỳ - dòng tiền ròng trong kỳ.
 */
@Service
@RequiredArgsConstructor
public class FinancialReportServiceImpl implements FinancialReportService {

    /**
     * Số tiền 0 cùng scale với cột tiền NUMERIC(19,2), để JSON luôn ra 0.00 như các
     * số tiền khác.
     */
    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(2);

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;

    /**
     * REPEATABLE READ: 2 query đọc cùng 1 snapshot. Giao dịch commit xen giữa 2
     * query sẽ làm số dư cuối kỳ và
     * dòng tiền trong kỳ lệch nhau, kéo theo số dư đầu kỳ sai.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public FinancialReportResponse generate(FinancialReportQuery request) {
        LocalDate from = request.fromDate();
        LocalDate to = request.toDate();
        RangeValidator.requireOrdered(from, to, MessageErrorReport.INVALID_DATE_RANGE);
        if (ChronoUnit.DAYS.between(from, to) >= FinancialReportQuery.MAX_PERIOD_DAYS) {
            throw new BusinessException(MessageErrorReport.PERIOD_TOO_LONG);
        }

        LocalDateTime periodEnd = to.plusDays(1).atStartOfDay(); // hết ngày toDate, không bao gồm
        List<DailyTransactionTotalView> daily = transactionRepository.sumByDayAndType(from.atStartOfDay(), periodEnd);
        List<TierBalanceView> closingTiers = accountRepository.sumBalanceByTierAt(periodEnd,
                AccountTierEnum.MEDIUM.getMinBalance(), AccountTierEnum.HIGH.getMinBalance(),
                TransactionTypeEnum.creditTypeNames());

        Map<TransactionTypeEnum, Flow> byType = daily.stream()
                .collect(Collectors.groupingBy(DailyTransactionTotalView::getTransactionType,
                        () -> new EnumMap<>(TransactionTypeEnum.class),
                        Collectors.reducing(Flow.ZERO, Flow::of, Flow::plus)));
        Flow total = byType.values().stream().reduce(Flow.ZERO, Flow::plus);

        ReportIntervalEnum groupBy = request.groupByOrDefault();
        return new FinancialReportResponse(from, to, groupBy, LocalDateTime.now(),
                balance(closingTiers, total.net()),
                transactions(byType, total),
                trend(daily, from, to, groupBy));
    }

    // Đủ mọi hạng theo thứ tự số dư; số dư đầu kỳ suy ngược từ cuối kỳ
    private static BalanceSummary balance(List<TierBalanceView> rows, BigDecimal netFlow) {
        Map<AccountTierEnum, TierBalanceView> byTier = rows.stream()
                .collect(Collectors.toMap(row -> AccountTierEnum.valueOf(row.getTier()), Function.identity()));

        List<TierBalance> tiers = Arrays.stream(AccountTierEnum.values())
                .map(tier -> {
                    TierBalanceView row = byTier.get(tier);
                    return row == null
                            ? TierBalance.of(tier, 0, ZERO_AMOUNT)
                            : TierBalance.of(tier, row.getAccountCount(), row.getTotalBalance());
                })
                .toList();

        BigDecimal closing = tiers.stream().map(TierBalance::totalBalance).reduce(ZERO_AMOUNT, BigDecimal::add);
        return new BalanceSummary(closing.subtract(netFlow), closing, netFlow,
                tiers.stream().mapToLong(TierBalance::accountCount).sum(), tiers);
    }

    // Đủ mọi loại giao dịch theo thứ tự enum, loại không có giao dịch: 0
    private static TransactionSummary transactions(Map<TransactionTypeEnum, Flow> byType, Flow total) {
        List<TypeSummary> types = Arrays.stream(TransactionTypeEnum.values())
                .map(type -> {
                    Flow flow = byType.getOrDefault(type, Flow.ZERO);
                    return new TypeSummary(type, flow.count(), flow.inflow().add(flow.outflow()), flow.fee());
                })
                .toList();
        return new TransactionSummary(total.count(), total.inflow(), total.outflow(), total.fee(), types);
    }

    // Đủ mọi chu kỳ chạm vào kỳ báo cáo, kể cả chu kỳ không có giao dịch; chu kỳ
    // đầu / cuối cắt theo from / to
    private static List<TrendPoint> trend(List<DailyTransactionTotalView> daily, LocalDate from, LocalDate to,
            ReportIntervalEnum groupBy) {
        Map<LocalDate, Flow> byPeriod = daily.stream()
                .collect(Collectors.groupingBy(row -> groupBy.startOf(row.getTransactionDate()),
                        Collectors.reducing(Flow.ZERO, Flow::of, Flow::plus)));

        return Stream.iterate(groupBy.startOf(from), start -> !start.isAfter(to), groupBy::next)
                .map(start -> {
                    LocalDate end = groupBy.next(start).minusDays(1);
                    return byPeriod.getOrDefault(start, Flow.ZERO).toTrendPoint(
                            start.isBefore(from) ? from : start,
                            end.isAfter(to) ? to : end);
                })
                .toList();
    }

    /**
     * Dòng tiền cộng dồn: số giao dịch, tiền vào, tiền ra (chưa gồm phí), phí đã
     * thu.
     */
    private record Flow(
            long count,
            BigDecimal inflow,
            BigDecimal outflow,
            BigDecimal fee) {

        static final Flow ZERO = new Flow(0, ZERO_AMOUNT, ZERO_AMOUNT, ZERO_AMOUNT);

        static Flow of(DailyTransactionTotalView row) {
            boolean credit = row.getTransactionType().isCredit();
            return new Flow(row.getTransactionCount(),
                    credit ? row.getTotalAmount() : ZERO_AMOUNT,
                    credit ? ZERO_AMOUNT : row.getTotalAmount(),
                    row.getTotalFee());
        }

        Flow plus(Flow other) {
            return new Flow(count + other.count, inflow.add(other.inflow), outflow.add(other.outflow),
                    fee.add(other.fee));
        }

        /** Biến động tổng số dư: tiền vào - tiền ra - phí. */
        BigDecimal net() {
            return inflow.subtract(outflow).subtract(fee);
        }

        TrendPoint toTrendPoint(LocalDate periodStart, LocalDate periodEnd) {
            return new TrendPoint(periodStart, periodEnd, count, inflow, outflow, fee, net());
        }
    }
}
