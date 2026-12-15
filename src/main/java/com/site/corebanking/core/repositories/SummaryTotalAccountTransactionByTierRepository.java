package com.site.corebanking.core.repositories;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.enums.AccountTierEnum;

public interface SummaryTotalAccountTransactionByTierRepository extends Repository<AccountEntity, Long> {
    public interface AccountTierCountView {
        AccountTierEnum getTier();

        long getAccountCount();

        BigDecimal getTotalBalance();

        long getTransactionCount();
    }

    @Query(value = """
            WITH count_transaction_account AS (
                SELECT
                    account_id,
                    COUNT(*) AS tx_count
                FROM transaction
                GROUP BY account_id
            ),
            tier_balance AS (
                SELECT
                    CASE WHEN a.balance >= :balanceTierHigh THEN 'HIGH'
                         WHEN a.balance >= :balanceTierMedium THEN 'MEDIUM'
                         ELSE 'LOW' END AS tier,
                    a.balance,
                    COALESCE(ctxa.tx_count, 0) AS tx_count
                FROM accounts a
                LEFT JOIN count_transaction_account ctxa ON ctxa.account_id = a.id
                WHERE a.account_status <> 'CLOSED'
            ),
            tier_list AS (
                SELECT 'LOW' AS tier, 1 AS sort_order
                UNION ALL
                SELECT 'MEDIUM', 2
                UNION ALL
                SELECT 'HIGH', 3
            ),
            tier_statistics AS (
                SELECT
                    tier,
                    COUNT(*) AS account_count,
                    SUM(balance) AS total_balance,
                    SUM(tx_count) AS transaction_count
                FROM tier_balance
                GROUP BY tier
            )
            SELECT
                tl.tier,
                COALESCE(ts.account_count, 0) AS account_count,
                COALESCE(ts.total_balance, 0) AS total_balance,
                COALESCE(ts.transaction_count, 0) AS transaction_count
            FROM tier_list tl
            LEFT JOIN tier_statistics ts ON ts.tier = tl.tier
            ORDER BY tl.sort_order
            """, nativeQuery = true)
    List<AccountTierCountView> get(
            @Param("balanceTierMedium") BigDecimal balanceTierMedium,
            @Param("balanceTierHigh") BigDecimal balanceTierHigh);

    default List<AccountTierCountView> execute() {
        return get(AccountTierEnum.MEDIUM.getMinBalance(), AccountTierEnum.HIGH.getMinBalance());
    }
}
