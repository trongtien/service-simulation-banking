package com.site.corebanking.core.repositories;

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

import com.site.corebanking.core.entities.AlertEntity;

@Repository
public interface AlertRepository extends JpaRepository<AlertEntity, Long>, JpaSpecificationExecutor<AlertEntity> {

    @Override
    @EntityGraph(attributePaths = "admin")
    Optional<AlertEntity> findById(Long id);

    @Override
    @EntityGraph(attributePaths = "admin")
    Page<AlertEntity> findAll(Specification<AlertEntity> spec, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AlertEntity a where a.id = :id")
    Optional<AlertEntity> findByIdForUpdate(@Param("id") Long id);
}
