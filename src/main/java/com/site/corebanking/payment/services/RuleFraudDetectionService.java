package com.site.corebanking.payment.services;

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

    private final RuleTransactionPipeline pipeline;
    private final AlertRepository alertRepository;

    @ConcurrencyLimit(limitString = "${app.fraud.max-concurrent-checks}")
    public void inspect(TransactionPostedEvent transaction) {
        if (!INSPECTED_TYPES.contains(transaction.transactionType())) {
            return;
        }
        for (RuleTransactionPipeline.TransactionValidTime violation : pipeline.execute(transaction)) {
            save(transaction, violation);
        }
    }

    private void save(TransactionPostedEvent transaction, RuleTransactionPipeline.TransactionValidTime violation) {
        AlertEntity alert = new AlertEntity();
        alert.setTransactionId(transaction.transactionId());
        alert.setAccountId(transaction.accountId());
        alert.setAlertRule(violation.rule());
        alert.setDescription(violation.description());
        alertRepository.save(alert);
        log.trace("Alert {} created: {} on transaction {} of account {}: {}", alert.getId(), violation.rule(),
                transaction.transactionId(), transaction.accountId(), violation.description());
    }
}
