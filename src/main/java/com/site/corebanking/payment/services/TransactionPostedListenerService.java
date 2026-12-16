package com.site.corebanking.payment.services;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.site.corebanking.core.utils.TransactionPostedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionPostedListenerService {

    private final RuleFraudDetectionService fraudDetectionService;

    @Async("applicationTaskExecutor")
    @TransactionalEventListener
    public void onTransactionPosted(TransactionPostedEvent event) {
        log.debug("[Transaction Listen]: transaction {} ({}, amount {}) of account {}, virtual thread: {}",
                event.transactionId(), event.transactionType(), event.amount(), event.accountId(),
                Thread.currentThread().isVirtual());
        try {
            fraudDetectionService.inspect(event);
        } catch (RuntimeException ex) {
            log.error("Fraud check failed for transaction {} of account {}", event.transactionId(),
                    event.accountId(), ex);
        }
    }
}
