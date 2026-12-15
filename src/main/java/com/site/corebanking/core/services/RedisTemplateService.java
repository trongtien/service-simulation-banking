package com.site.corebanking.core.services;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class RedisTemplateService {
    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;

    public void save(String key, Object value, Duration baseTtl, int jitterPercent) {
        long baseSeconds = baseTtl.getSeconds();
        long jitterRange = (baseSeconds * jitterPercent) / 100;

        /**
         * Mã tố đa 30s
         * baseTtl = 600
         * jitterPercent = 25
         * jitterRange = 600 * 25 / 100 = 150
         * randomJitter + or - 150
         *
         */
        long randomJitter = ThreadLocalRandom.current().nextLong(-jitterRange, jitterRange + 1);
        long finalTtlSeconds = Math.max(30, baseSeconds + randomJitter); // tối thiểu 30s
        String valueSet = jsonMapper.writeValueAsString(value);
        redis.opsForValue().set(key, valueSet, Duration.ofSeconds(finalTtlSeconds));
    }

    public String get(String key) {
        return redis.opsForValue().get(key);
    }

    public <T> Optional<T> convertJson(String key, Class<T> type) {
        String json = get(key);
        if (json == null) {
            return Optional.empty();
        }

        Optional<T> parseJson = Optional.of(jsonMapper.readValue(json, type));
        return parseJson;
    }
}
