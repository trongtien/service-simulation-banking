package com.site.corebanking.core.repositories;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.core.repositories.view.DailyTransactionTotalView;

@Repository
public interface TransactionRepository
        extends JpaRepository<TransactionEntity, Long>, JpaSpecificationExecutor<TransactionEntity> {

    boolean existsByAccountIdAndTransactionTypeAndTransactionTimeGreaterThanEqual(Long accountId,
            TransactionTypeEnum transactionType, LocalDateTime from);

    /**
     * Số giao dịch, tổng tiền và tổng phí theo (ngày, loại giao dịch)
     * gom tiếp theo tuần / tháng.
     * Lọc theo khoảng thời gian dùng index idx_transaction_time. Ngày không có giao
     * dịch thì không có dòng.
     */
    @Query("""
            select cast(t.transactionTime as LocalDate) as transactionDate,
                   t.transactionType as transactionType,
                   count(t) as transactionCount,
                   sum(t.amount) as totalAmount,
                   sum(t.fee) as totalFee
            from TransactionEntity t
            where t.transactionTime >= :from and t.transactionTime < :to
            group by cast(t.transactionTime as LocalDate), t.transactionType
            """)
    List<DailyTransactionTotalView> sumByDayAndType(@Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
