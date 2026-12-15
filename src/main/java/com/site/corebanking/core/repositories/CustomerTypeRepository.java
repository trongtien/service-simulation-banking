package com.site.corebanking.core.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.CustomerTypeEntity;

@Repository
public interface CustomerTypeRepository extends JpaRepository<CustomerTypeEntity, String> {
    List<CustomerTypeEntity> findAllByOrderByCodeAsc();
}
