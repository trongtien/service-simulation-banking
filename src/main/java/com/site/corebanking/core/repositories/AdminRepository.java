package com.site.corebanking.core.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.enums.AdminStatusEnum;

@Repository
public interface AdminRepository extends JpaRepository<AdminEntity, Long> {
    @Query("""
            select a from AdminEntity a
            where a.username = :username
                and a.adminStatus = com.site.corebanking.core.enums.AdminStatusEnum.ACTIVE
            """)
    Optional<AdminEntity> findActiveByUsername(@Param("username") String username);

    Optional<AdminEntity> findByUsernameAndAdminStatus(String username, AdminStatusEnum adminStatus);
}
