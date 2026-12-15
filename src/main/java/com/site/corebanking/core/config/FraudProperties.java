package com.site.corebanking.core.config;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.fraud")
public record FraudProperties(
        BigDecimal largeAmount,
        int maxTransactions,
        Duration frequencyWindow) {
}
