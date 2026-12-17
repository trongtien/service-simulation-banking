package com.site.corebanking.core.repositories;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.UserDeviceEntity;

@Repository
public interface UserDeviceRepository extends JpaRepository<UserDeviceEntity, Long> {
    /**
     * Khóa dòng để 2 request dùng cùng 1 refresh token không cùng đổi được token
     * mới.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from UserDeviceEntity d where d.refreshTokenHash = :hash")
    Optional<UserDeviceEntity> findByRefreshTokenHashForUpdate(@Param("hash") String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from UserDeviceEntity d where d.cusNo = :cusNo and d.refreshTokenHash is not null order by d.id")
    List<UserDeviceEntity> findActiveSessionsForUpdate(@Param("cusNo") String cusNo);

    /** Phiên chưa đăng xuất và khách hàng chưa bị xóa. */
    @Query("""
            select count(d) > 0
            from UserDeviceEntity d
            join CustomerEntity c on c.cusNo = d.cusNo
            where d.id = :id and d.refreshTokenHash is not null and c.deleted = false
            """)
    boolean existsActiveSession(@Param("id") Long id);
}
