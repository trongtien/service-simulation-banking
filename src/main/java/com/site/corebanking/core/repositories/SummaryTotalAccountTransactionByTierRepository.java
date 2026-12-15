package com.site.corebanking.core.repositories;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.enums.AccountTierEnum;
import com.site.corebanking.report.dto.responses.TotalAccountTransactionByTierResponse;

public interface SummaryTotalAccountTransactionByTierRepository extends Repository<AccountEntity, Long> {
    @Query(value = """
            SELECT t.tier,
                   COUNT(a.id) AS account_count,
                   COALESCE(SUM(tx.tx_count), 0) AS transaction_count
            FROM (VALUES ('LOW', 1), ('MEDIUM', 2), ('HIGH', 3)) AS t(tier, sort_order)
            LEFT JOIN accounts a ON a.account_status <> 'CLOSED'
                AND t.tier = CASE WHEN a.balance >= :highMin THEN 'HIGH'
                                  WHEN a.balance >= :mediumMin THEN 'MEDIUM'
                                  ELSE 'LOW' END
            LEFT JOIN (SELECT account_id, COUNT(*) AS tx_count
                       FROM transaction
                       GROUP BY account_id) tx ON tx.account_id = a.id
            GROUP BY t.tier, t.sort_order
            ORDER BY t.sort_order
            """, nativeQuery = true)
    List<TotalAccountTransactionByTierResponse> get(@Param("mediumMin") BigDecimal mediumMin,
            @Param("highMin") BigDecimal highMin);

    default List<TotalAccountTransactionByTierResponse> execute() {
        return get(AccountTierEnum.MEDIUM.getMinBalance(), AccountTierEnum.HIGH.getMinBalance());
    }
}
