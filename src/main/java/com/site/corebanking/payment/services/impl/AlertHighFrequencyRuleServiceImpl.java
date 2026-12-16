package com.site.corebanking.payment.services.impl;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.site.corebanking.core.config.FraudProperties;
import com.site.corebanking.core.enums.AlertRuleEnum;
import com.site.corebanking.core.repositories.TransactionRepository;
import com.site.corebanking.core.services.RedisAsideService;
import com.site.corebanking.core.utils.TransactionPostedEvent;
import com.site.corebanking.payment.services.AlertFraudRuleService;
import com.site.corebanking.payment.services.RuleFraudDetectionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Order(2)
@Component
@RequiredArgsConstructor
public class AlertHighFrequencyRuleServiceImpl implements AlertFraudRuleService {
    private final TransactionRepository transactionRepository;
    private final FraudProperties properties;
    private final RedisAsideService redisAsideService;

    @Override
    public AlertRuleEnum type() {
        return AlertRuleEnum.HIGH_FREQUENCY;
    }

    @Override
    public Optional<String> check(TransactionPostedEvent transaction) {
        log.trace("[Rule Hight Frequency] - check transaction {}", transaction);
        long count = countTransactionInTime(transaction);
        if (count != properties.maxTransactions()) {
            log.trace("[Rule Hight Frequency] - CHECK PASSS");
            return Optional.empty();
        }
        return Optional.of("%d giao dịch trong %d giây".formatted(count, properties.frequencyWindow().toSeconds()));
    }

    private long countTransactionInTime(TransactionPostedEvent transaction) {
        long timeMs = transaction.transactionTime().toInstant(ZoneOffset.UTC).toEpochMilli();
        String keyRuleValidTimeTransaction = "fraud:valid:time:transaction:" + transaction.accountId();

        try {
            return redisAsideService.countInTime(
                    keyRuleValidTimeTransaction,
                    transaction.transactionId().toString(),
                    timeMs,
                    properties.frequencyWindow());
        } catch (DataAccessException e) {
            log.warn("Redis lỗi, đếm bằng DB: {}", e.getMessage());
            return countByDatabase(transaction);
        }
    }

    private long countByDatabase(TransactionPostedEvent transaction) {
        LocalDateTime from = transaction.transactionTime().minus(properties.frequencyWindow());
        return transactionRepository
                .countByAccountIdAndTransactionTypeInAndTransactionTimeAfterAndIdLessThanEqual(
                        transaction.accountId(), RuleFraudDetectionService.INSPECTED_TYPES, from,
                        transaction.transactionId());
    }
}
