package com.site.corebanking.payment.services.impl;

import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.site.corebanking.core.config.FraudProperties;
import com.site.corebanking.core.enums.AlertRuleEnum;
import com.site.corebanking.core.utils.TransactionPostedEvent;
import com.site.corebanking.payment.services.AlertFraudRuleService;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@Order(1)
@Slf4j
@AllArgsConstructor
public class AlertLargeAmountRuleServiceImpl implements AlertFraudRuleService {
    private final FraudProperties properties;

    public AlertRuleEnum type() {
        return AlertRuleEnum.LARGE_AMOUNT;
    }

    public Optional<String> check(TransactionPostedEvent transaction) {
        log.trace("[Rule Large Amount] - check transaction {}", transaction);
        if (transaction.amount().compareTo(properties.largeAmount()) <= 0) {
            log.trace("[Rule Large Amount] - CHECK PASS");
            return Optional.empty();
        }

        return Optional.of("Số tiền %s vượt ngưỡng %s".formatted(
                transaction.amount().toPlainString(), properties.largeAmount().toPlainString()));
    }
}
