package com.site.corebanking.core.repositories;

import java.time.LocalDateTime;
import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.enums.TransactionTypeEnum;

@Repository
public interface TransactionRepository
        extends JpaRepository<TransactionEntity, Long>, JpaSpecificationExecutor<TransactionEntity> {

    boolean existsByAccountIdAndTransactionTypeAndTransactionTimeGreaterThanEqual(Long accountId,
            TransactionTypeEnum transactionType, LocalDateTime from);

    long countByAccountIdAndTransactionTypeInAndTransactionTimeAfterAndIdLessThanEqual(Long accountId,
            Collection<TransactionTypeEnum> transactionTypes, LocalDateTime from, Long maxId);
}
