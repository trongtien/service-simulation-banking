package com.site.corebanking.core.repositories;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.enums.TransactionTypeEnum;

public interface SummaryTransactionByAnnualRepository extends Repository<TransactionEntity, Long> {
    public interface SummaryTransactionByAnnualView {
        long getTransactionCount();

        BigDecimal getTotalAmount();

        BigDecimal getMaxAmount();

        BigDecimal getMinAmount();

        BigDecimal getAverageAmount();

        BigDecimal getTotalFee();
    }

    @Query(value = """
            SELECT  COUNT(*) AS transactionCount,
                    COALESCE(SUM(t.amount), 0) AS totalAmount,
                    MAX(t.amount) AS maxAmount,
                    MIN(t.amount) AS minAmount,
                    ROUND(AVG(t.amount), 2) AS averageAmount,
                    COALESCE(SUM(t.fee), 0) AS totalFee
            FROM    transaction t
            WHERE   t.transaction_time >= :fromDate
              AND   t.transaction_time <= :toDate
              AND   t.transaction_type IN (:transactionTypes)
            """, nativeQuery = true)
    SummaryTransactionByAnnualView get(@Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            @Param("transactionTypes") List<String> transactionTypes);

    default SummaryTransactionByAnnualView execute(LocalDateTime fromDate, LocalDateTime toDate,
            List<TransactionTypeEnum> transactionTypes) {
        List<String> transactionQuery = List.of(
                TransactionTypeEnum.DEPOSIT.name(),
                TransactionTypeEnum.WITHDRAW.name(),
                TransactionTypeEnum.TRANSFER_OUT.name());

        if (transactionTypes != null && !transactionTypes.isEmpty()) {
            transactionQuery = transactionTypes.stream().filter(Objects::nonNull).map(Enum::name).toList();
        }

        return get(fromDate, toDate, transactionQuery);
    }
}
