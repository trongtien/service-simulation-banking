package com.site.corebanking.core.repositories;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.report.dto.responses.SummaryTransactionByAnnualResponse;

public interface SummaryTransactionByAnnualRepository extends Repository<TransactionEntity, Long> {
    @Query(value = """
            SELECT COUNT(*) AS transactionCount,
                   COALESCE(SUM(t.amount), 0) AS totalAmount,
                   MAX(t.amount) AS maxAmount,
                   MIN(t.amount) AS minAmount,
                   ROUND(AVG(t.amount), 2) AS averageAmount,
                   COALESCE(SUM(t.fee), 0) AS totalFee
            FROM transaction t
            WHERE t.transaction_time >= :fromDate
              AND t.transaction_time <= :toDate
              AND t.transaction_type IN (:transactionTypes)
            """, nativeQuery = true)
    SummaryTransactionByAnnualResponse get(@Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            @Param("transactionTypes") List<String> transactionTypes);

    /** Không truyền loại giao dịch: bỏ TRANSFER_IN (trùng TRANSFER_OUT) và phí duy trì. */
    default SummaryTransactionByAnnualResponse execute(LocalDateTime fromDate, LocalDateTime toDate,
            List<String> transactionTypes) {
        List<String> transactionQuery = List.of(
                TransactionTypeEnum.DEPOSIT.name(),
                TransactionTypeEnum.WITHDRAW.name(),
                TransactionTypeEnum.TRANSFER_OUT.name());

        if (!transactionTypes.isEmpty()) {
            transactionQuery = transactionTypes;
        }

        return get(fromDate, toDate, transactionQuery);
    }
}
