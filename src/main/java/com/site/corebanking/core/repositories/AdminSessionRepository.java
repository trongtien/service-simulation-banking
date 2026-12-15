package com.site.corebanking.core.repositories;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.AdminSessionEntity;

@Repository
public interface AdminSessionRepository extends JpaRepository<AdminSessionEntity, Long> {
    /** Khóa dòng để 2 request dùng cùng 1 refresh token không cùng đổi được token mới. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AdminSessionEntity s where s.refreshTokenHash = :hash")
    Optional<AdminSessionEntity> findByRefreshTokenHashForUpdate(@Param("hash") String hash);

    /** Phiên chưa đăng xuất và admin không bị khóa. */
    @Query("""
            select count(s) > 0
            from AdminSessionEntity s
            where s.id = :id and s.refreshTokenHash is not null
              and s.admin.adminStatus = com.site.corebanking.core.enums.AdminStatusEnum.ACTIVE
            """)
    boolean existsActiveSession(@Param("id") Long id);
}
