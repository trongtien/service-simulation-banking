package com.site.corebanking.core.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.AccountStatusHistoryEntity;

@Repository
public interface AccountStatusHistoryRepository extends JpaRepository<AccountStatusHistoryEntity, Long> {
    @EntityGraph(attributePaths = "changedBy")
    Page<AccountStatusHistoryEntity> findByAccountId(Long accountId, Pageable pageable);
}
