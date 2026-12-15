package com.site.corebanking.core.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.site.corebanking.core.entities.TransferEntity;

@Repository
public interface TransferRepository extends JpaRepository<TransferEntity, Long> {
}
