package com.site.corebanking.payment.services;

import java.util.List;
import java.util.Set;

import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.stereotype.Service;

import com.site.corebanking.core.entities.AlertEntity;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.core.repositories.AlertRepository;
import com.site.corebanking.core.utils.TransactionPostedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class RuleFraudDetectionService {
    public static final Set<TransactionTypeEnum> INSPECTED_TYPES = Set.of(
            TransactionTypeEnum.DEPOSIT, TransactionTypeEnum.WITHDRAW, TransactionTypeEnum.TRANSFER_OUT);

    private final List<AlertFraudRuleService> rules;
    private final AlertRepository alertRepository;

    @ConcurrencyLimit(limitString = "${app.fraud.max-concurrent-checks}")
    public void inspect(TransactionPostedEvent transaction) {
        if (!INSPECTED_TYPES.contains(transaction.transactionType())) {
            return;
        }
        for (AlertFraudRuleService rule : rules) {
            rule.check(transaction).ifPresent(description -> save(transaction, rule, description));
        }
    }

    private void save(TransactionPostedEvent transaction, AlertFraudRuleService rule, String description) {
        AlertEntity alert = new AlertEntity();
        alert.setTransactionId(transaction.transactionId());
        alert.setAccountId(transaction.accountId());
        alert.setAlertRule(rule.type());
        alert.setDescription(description);
        alertRepository.save(alert);
        log.warn("Alert {} created: {} on transaction {} of account {}: {}", alert.getId(), rule.type(),
                transaction.transactionId(), transaction.accountId(), description);
    }
}
