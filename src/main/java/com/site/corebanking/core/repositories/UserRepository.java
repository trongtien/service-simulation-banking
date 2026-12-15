package com.site.corebanking.core.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.UserEntity;

/** "Active" = khách hàng của user chưa bị xóa mềm. */
@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {
    @Query("select u from UserEntity u join fetch u.customer c where u.username = :username and c.deleted = false")
    Optional<UserEntity> findActiveByUsername(@Param("username") String username);

    @Query("select u from UserEntity u join fetch u.customer c where c.cusNo = :cusNo and c.deleted = false")
    Optional<UserEntity> findActiveByCusNo(@Param("cusNo") String cusNo);

    boolean existsByUsername(String username);

    boolean existsByCustomerCusNo(String cusNo);
}
