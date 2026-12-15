package com.site.corebanking.core.repositories;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.site.corebanking.core.entities.TransactionEntity;

public interface SummaryTransactionTrendRepository extends Repository<TransactionEntity, Long> {
    public interface SummaryTransactionTrendView {
        LocalDate getTransactionDate();

        long getTransactionCount();

        BigDecimal getTotalAmount();
    }

    @Query(value = """
            SELECT      CAST(t.transaction_time AS DATE) AS transaction_date,
                        COUNT(*) AS transaction_count,
                        SUM(t.amount) AS total_amount
            FROM        transaction t
            WHERE       t.transaction_time >= :fromDate
                        AND t.transaction_time <= :toDate
                        AND t.transaction_type IN ('DEPOSIT', 'WITHDRAW', 'TRANSFER_OUT')
            GROUP BY    CAST(t.transaction_time AS DATE)
            ORDER BY    transaction_date
            """, nativeQuery = true)
    List<SummaryTransactionTrendView> get(
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate);
}
