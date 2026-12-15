package com.site.corebanking.core.repositories;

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

    boolean existsByIdAndCustomerCusNo(Long id, String cusNo);

    boolean existsByCustomerCusNoAndAccountStatusNot(String cusNo, AccountStatusEnum accountStatus);

    @Query("select a.id from AccountEntity a where a.accountStatus = :accountStatus order by a.id")
    List<Long> findIdsByAccountStatus(@Param("accountStatus") AccountStatusEnum accountStatus);
}
