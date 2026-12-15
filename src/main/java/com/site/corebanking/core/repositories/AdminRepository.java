package com.site.corebanking.core.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.enums.AdminStatusEnum;

@Repository
public interface AdminRepository extends JpaRepository<AdminEntity, Long> {
    Optional<AdminEntity> findByUsernameAndAdminStatus(String username, AdminStatusEnum adminStatus);
}
