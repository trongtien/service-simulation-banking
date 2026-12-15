package com.site.corebanking.account.services.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.account.services.ProvinceService;
import com.site.corebanking.core.entities.ProvinceEntity;
import com.site.corebanking.core.repositories.ProvinceRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProvinceServiceImpl implements ProvinceService {

    private final ProvinceRepository provinceRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ProvinceEntity> getAll() {
        return provinceRepository.findAllByOrderByCodeAsc();
    }
}
