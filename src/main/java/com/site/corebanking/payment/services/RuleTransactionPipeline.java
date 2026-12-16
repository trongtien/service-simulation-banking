package com.site.corebanking.payment.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.site.corebanking.core.enums.AlertRuleEnum;
import com.site.corebanking.core.utils.TransactionPostedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class RuleTransactionPipeline {
    private final List<AlertFraudRuleService> rules;

    public record TransactionValidTime(AlertRuleEnum rule, String description) {
    }

    public List<TransactionValidTime> execute(TransactionPostedEvent transaction) {
        List<TransactionValidTime> ruleCheck = new ArrayList<>();
        for (AlertFraudRuleService rule : rules) {
            try {
                log.trace("[Rule transaction pipe lint] - Run rule pipeline step type {} | transction {}", rule.type(),
                        transaction);
                rule.check(transaction)
                        .ifPresent(description -> ruleCheck.add(new TransactionValidTime(rule.type(), description)));
            } catch (RuntimeException e) {
                log.error("Rule {} lỗi với giao dịch {}", rule.type(), transaction.transactionId(), e);
            }
        }

        return ruleCheck;
    }
}
