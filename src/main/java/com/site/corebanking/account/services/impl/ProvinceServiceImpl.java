package com.site.corebanking.account.services.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.site.corebanking.account.constants.CacheKeyProvince;
import com.site.corebanking.account.dto.responses.ProvinceResponse;
import com.site.corebanking.account.services.ProvinceService;
import com.site.corebanking.core.repositories.ProvinceRepository;
import com.site.corebanking.core.services.RedisAsideService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProvinceServiceImpl implements ProvinceService {
    private final ProvinceRepository provinceRepository;
    private final RedisAsideService redisAsideService;

    @Override
    public List<ProvinceResponse> getAll() {
        ProvinceResponse[] provinces = redisAsideService.getOrLoad(
                CacheKeyProvince.PROVINCE_ALL_PREFIX,
                ProvinceResponse[].class,
                CacheKeyProvince.PROFILE_ALL_TTL,
                this::loadData);

        return List.of(provinces);
    }

    private ProvinceResponse[] loadData() {
        return provinceRepository.findAllByOrderByCodeAsc().stream()
                .map(ProvinceResponse::from)
                .toArray(ProvinceResponse[]::new);
    }
}
