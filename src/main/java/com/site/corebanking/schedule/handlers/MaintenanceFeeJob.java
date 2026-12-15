package com.site.corebanking.schedule.handlers;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.services.TransactionFreeService;
import com.site.corebanking.payment.services.TransactionService;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class MaintenanceFeeJob {

    private final AccountRepository accountRepository;
    private final TransactionService transactionService;
    private final BigDecimal amount;

    public MaintenanceFeeJob(AccountRepository accountRepository, TransactionService transactionService) {
        this.accountRepository = accountRepository;
        this.transactionService = transactionService;
        this.amount = TransactionFreeService.getMaintenaneFree();
    }

    @Scheduled(cron = "${app.maintenance-fee.cron}")
    public void run() {
        List<Long> accountIds = accountRepository.findIdsByAccountStatus(AccountStatusEnum.ACTIVE);
        int charged = 0;
        for (Long accountId : accountIds) {
            try {
                if (transactionService.chargeMaintenanceFee(accountId, amount)) {
                    charged++;
                }
            } catch (RuntimeException ex) {
                log.warn("Maintenance fee not charged for account {}: {}", accountId, ex.toString());
            }
        }
        log.info("Maintenance fee: charged {} of {} active accounts", charged, accountIds.size());
    }
}
