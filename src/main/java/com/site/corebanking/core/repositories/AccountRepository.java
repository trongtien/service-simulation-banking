package com.site.corebanking.core.repositories;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.repositories.view.AccountTierCountView;
import com.site.corebanking.core.repositories.view.TierBalanceView;

@Repository
public interface AccountRepository
        extends JpaRepository<AccountEntity, Long>, JpaSpecificationExecutor<AccountEntity> {

    @Override
    @EntityGraph(attributePaths = "customer")
    Optional<AccountEntity> findById(Long id);

    @Override
    @EntityGraph(attributePaths = "customer")
    Page<AccountEntity> findAll(Specification<AccountEntity> spec, Pageable pageable);

    /**
     * SELECT ... FOR UPDATE: khóa dòng tài khoản tới hết transaction. Mọi thao tác
     * ghi (đổi số dư, hạn mức,
     * trạng thái) phải đọc tài khoản qua hàm này để 2 request đồng thời không ghi
     * đè số dư của nhau.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AccountEntity a where a.id = :id")
    Optional<AccountEntity> findByIdForUpdate(@Param("id") Long id);

    boolean existsByCustomerCusNoAndAccountStatusNot(String cusNo, AccountStatusEnum accountStatus);

    @Query("select a.id from AccountEntity a where a.accountStatus = :accountStatus order by a.id")
    List<Long> findIdsByAccountStatus(@Param("accountStatus") AccountStatusEnum accountStatus);

    /**
     * Số tài khoản chưa đóng và tổng số giao dịch của chúng, gom theo hạng số dư
     * hiện tại (AccountTierEnum).
     * Giao dịch được đếm sẵn theo account_id (đọc index idx_transaction_account_id)
     * rồi mới join vào tài khoản:
     * mỗi bảng chỉ quét 1 lần, không cần COUNT(DISTINCT) trên kết quả join.
     * Tên hạng trong CASE phải khớp AccountTierEnum; hạng không có tài khoản nào
     * thì không có dòng trả về.
     */
    @Query(value = """
            SELECT tiered.tier AS tier,
                   COUNT(*) AS accountCount,
                   COALESCE(SUM(tiered.tx_count), 0) AS transactionCount
            FROM (SELECT CASE WHEN a.balance >= :highMin THEN 'HIGH'
                              WHEN a.balance >= :mediumMin THEN 'MEDIUM'
                              ELSE 'LOW' END AS tier,
                         tx.tx_count
                  FROM accounts a
                  LEFT JOIN (SELECT account_id, COUNT(*) AS tx_count
                             FROM transaction
                             GROUP BY account_id) tx ON tx.account_id = a.id
                  WHERE a.account_status <> 'CLOSED') tiered
            GROUP BY tiered.tier
            """, nativeQuery = true)
    List<AccountTierCountView> countByTier(@Param("mediumMin") BigDecimal mediumMin,
            @Param("highMin") BigDecimal highMin);

    /**
     * Số tài khoản và tổng số dư tại thời điểm {@code at}, gom theo hạng số dư
     * (AccountTierEnum).
     * Số dư chỉ đổi qua giao dịch, nên số dư lúc {@code at} = số dư hiện tại - dòng
     * tiền ròng của các giao dịch
     * từ {@code at} trở đi (tiền vào cộng, tiền ra trừ, phí luôn trừ). Các giao
     * dịch đó được cộng sẵn theo
     * account_id (lọc theo index idx_transaction_time) rồi mới join vào tài khoản.
     * Bỏ tài khoản mở sau {@code at}, và tài khoản đã đóng có số dư 0 lúc
     * {@code at} (đóng tài khoản đòi số dư 0,
     * nên tài khoản đóng còn tiền lúc {@code at} chắc chắn đang mở khi đó). Tổng số
     * dư vì thế vẫn đủ.
     * Tên hạng trong CASE phải khớp AccountTierEnum; hạng không có tài khoản nào
     * thì không có dòng trả về.
     */
    @Query(value = """
            SELECT tiered.tier AS tier,
                   COUNT(*) AS accountCount,
                   COALESCE(SUM(tiered.balance), 0) AS totalBalance
            FROM (SELECT CASE WHEN snapshot.balance >= :highMin THEN 'HIGH'
                              WHEN snapshot.balance >= :mediumMin THEN 'MEDIUM'
                              ELSE 'LOW' END AS tier,
                         snapshot.balance
                  FROM (SELECT a.balance - COALESCE(later.net_flow, 0) AS balance,
                               a.account_status
                        FROM accounts a
                        LEFT JOIN (SELECT account_id,
                                          SUM(CASE WHEN transaction_type IN (:creditTypes) THEN amount
                                                   ELSE -amount END - fee) AS net_flow
                                   FROM transaction
                                   WHERE transaction_time >= :at
                                   GROUP BY account_id) later ON later.account_id = a.id
                        WHERE a.created_at < :at) snapshot
                  WHERE snapshot.account_status <> 'CLOSED' OR snapshot.balance <> 0) tiered
            GROUP BY tiered.tier
            """, nativeQuery = true)
    List<TierBalanceView> sumBalanceByTierAt(@Param("at") LocalDateTime at,
            @Param("mediumMin") BigDecimal mediumMin,
            @Param("highMin") BigDecimal highMin,
            @Param("creditTypes") List<String> creditTypes);
}
