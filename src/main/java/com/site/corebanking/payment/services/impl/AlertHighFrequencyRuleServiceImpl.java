package com.site.corebanking.payment.services.impl;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.site.corebanking.core.config.FraudProperties;
import com.site.corebanking.core.enums.AlertRuleEnum;
import com.site.corebanking.core.repositories.TransactionRepository;
import com.site.corebanking.core.utils.TransactionPostedEvent;
import com.site.corebanking.payment.services.AlertFraudRuleService;
import com.site.corebanking.payment.services.RuleFraudDetectionService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AlertHighFrequencyRuleServiceImpl implements AlertFraudRuleService {
    private final TransactionRepository transactionRepository;
    private final FraudProperties properties;

    @Override
    public AlertRuleEnum type() {
        return AlertRuleEnum.HIGH_FREQUENCY;
    }

    @Override
    public Optional<String> check(TransactionPostedEvent transaction) {
        LocalDateTime from = transaction.transactionTime().minus(properties.frequencyWindow());
        long count = transactionRepository
                .countByAccountIdAndTransactionTypeInAndTransactionTimeAfterAndIdLessThanEqual(
                        transaction.accountId(), RuleFraudDetectionService.INSPECTED_TYPES, from,
                        transaction.transactionId());
        if (count != properties.maxTransactions()) {
            return Optional.empty();
        }
        return Optional.of("%d giao dịch trong %d giây".formatted(count, properties.frequencyWindow().toSeconds()));
    }
}
