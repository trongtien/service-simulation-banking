package com.site.corebanking.account.services.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.site.corebanking.account.caching.ProvinceCache;
import com.site.corebanking.account.dto.responses.ProvinceResponse;
import com.site.corebanking.account.services.ProvinceService;
import com.site.corebanking.core.repositories.ProvinceRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProvinceServiceImpl implements ProvinceService {
    private final ProvinceRepository provinceRepository;
    private final ProvinceCache provinceCache;

    @Override
    public List<ProvinceResponse> getAll() {
        Optional<List<ProvinceResponse>> cached = provinceCache.get();

        if (cached.isPresent()) {
            log.info("Load data list province to from caching");
            return cached.get();
        }

        List<ProvinceResponse> provinces = provinceRepository.findAllByOrderByCodeAsc().stream()
                .map(ProvinceResponse::from)
                .toList();
        provinceCache.put(provinces);

        return provinces;
    }
}
