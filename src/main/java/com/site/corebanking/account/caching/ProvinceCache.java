package com.site.corebanking.account.caching;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.site.corebanking.account.dto.responses.ProvinceResponse;
import com.site.corebanking.core.services.RedisTemplateService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProvinceCache {
    private static final String KEY = "province:all";
    private static final Duration TTL = Duration.ofHours(24);
    private static final int JITTER_PERCENT = 10;

    private final RedisTemplateService redis;

    public Optional<List<ProvinceResponse>> get() {
        try {
            return redis.convertJson(KEY, ProvinceResponse[].class).map(Arrays::asList);
        } catch (DataAccessException | JacksonException e) {
            log.warn("Failed write cahing error {}: {}", KEY, e.getMessage());
            return Optional.empty();
        }
    }

    public void put(List<ProvinceResponse> provinces) {
        try {
            redis.save(KEY, provinces, TTL, JITTER_PERCENT);
        } catch (DataAccessException | JacksonException e) {
            log.warn("Failed write cahing error {}: {}", KEY, e.getMessage());
        }
    }
}
