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

import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.repositories.view.ProvinceCustomerCountView;

@Repository
public interface CustomerRepository
        extends JpaRepository<CustomerEntity, Long>, JpaSpecificationExecutor<CustomerEntity> {
    @Override
    @EntityGraph(attributePaths = "province")
    Optional<CustomerEntity> findById(Long id);

    @EntityGraph(attributePaths = "province")
    Optional<CustomerEntity> findByIdAndDeletedFalse(Long id);

    /** Danh sách có lọc + phân trang: JOIN luôn tỉnh/thành (tránh N+1), câu COUNT không JOIN. */
    @Override
    @EntityGraph(attributePaths = "province")
    Page<CustomerEntity> findAll(Specification<CustomerEntity> spec, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CustomerEntity c where c.id = :id and c.deleted = false")
    Optional<CustomerEntity> findActiveByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CustomerEntity c where c.cusNo = :cusNo and c.deleted = false")
    Optional<CustomerEntity> findActiveByCusNoForUpdate(@Param("cusNo") String cusNo);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    boolean existsByCccd(String cccd);

    boolean existsByCusNo(String cusNo);

    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByPhoneAndIdNot(String phone, Long id);

    @Query("""
            select p.code as provinceCode, p.name as provinceName, p.region as region, count(c.id) as customerCount
            from ProvinceEntity p
            left join CustomerEntity c on c.province = p and c.deleted = false
            group by p.code, p.name, p.region
            order by count(c.id) desc, p.code
            """)
    List<ProvinceCustomerCountView> countByProvince();
}
