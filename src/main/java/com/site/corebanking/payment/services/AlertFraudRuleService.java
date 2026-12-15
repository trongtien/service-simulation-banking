package com.site.corebanking.payment.services;

import java.util.Optional;

import com.site.corebanking.core.enums.AlertRuleEnum;
import com.site.corebanking.core.utils.TransactionPostedEvent;

public interface AlertFraudRuleService {
    AlertRuleEnum type();

    Optional<String> check(TransactionPostedEvent transaction);
}
