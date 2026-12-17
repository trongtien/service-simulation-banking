package com.site.corebanking.core.repositories;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.AdminDeviceEntity;

@Repository
public interface AdminDeviceRepository extends JpaRepository<AdminDeviceEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from AdminDeviceEntity d where d.refreshTokenHash = :hash")
    Optional<AdminDeviceEntity> findByRefreshTokenHashForUpdate(@Param("hash") String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from AdminDeviceEntity d where d.admin.id = :adminId and d.refreshTokenHash is not null order by d.id")
    List<AdminDeviceEntity> findActiveSessionsForUpdate(@Param("adminId") Long adminId);

    @Query("""
            select count(d) > 0
            from AdminDeviceEntity d
            where d.id = :id and d.refreshTokenHash is not null
              and d.admin.adminStatus = com.site.corebanking.core.enums.AdminStatusEnum.ACTIVE
            """)
    boolean existsActiveSession(@Param("id") Long id);
}
