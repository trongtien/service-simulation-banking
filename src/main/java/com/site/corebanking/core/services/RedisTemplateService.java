package com.site.corebanking.core.services;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RedisTemplateService {
    private final StringRedisTemplate redis;

    public void save(String key, String value, Duration baseTtl, int jitterPercent) {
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

        redis.opsForValue().set(key, value, Duration.ofSeconds(finalTtlSeconds));
    }

    public String get(String key) {
        return redis.opsForValue().get(key);
    }
}
