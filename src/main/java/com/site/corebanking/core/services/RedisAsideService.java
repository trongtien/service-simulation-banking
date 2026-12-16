package com.site.corebanking.core.services;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisAsideService {
    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;
    private static final int DEFAULT_JITTER_PERCENT = 10;

    public long countInTime(String key, String member, long currentTimeMs, Duration timeValidAccept) {
        // currentTimeMs time record
        // timeValidAccept between time
        // cutoffMs remove old record not in beetween
        long cutoffMs = currentTimeMs - timeValidAccept.toMillis();

        List<Object> results = redis.execute(new SessionCallback<List<Object>>() {
            @Override
            @SuppressWarnings("unchecked")
            public <K, V> List<Object> execute(RedisOperations<K, V> operations) {
                RedisOperations<String, String> ops = (RedisOperations<String, String>) operations;
                ops.multi();
                ops.opsForZSet().removeRangeByScore(key, 0, cutoffMs);
                ops.opsForZSet().add(key, member, currentTimeMs);
                ops.expire(key, timeValidAccept);
                ops.opsForZSet().zCard(key);

                return ops.exec();
            }
        });

        log.trace("[Redis] - Set count for key {}", key);
        log.trace("[Redis] - key {} - ctums {} - currentTimeMs {} - timeValidAccept {} - count value {} ",
                key, cutoffMs, timeValidAccept, results.getLast());

        return (long) results.getLast();
    }

    public <T> T getOrLoad(String key, Class<T> type, Duration ttl, Supplier<T> loader) {
        try {
            Optional<T> cached = convertJson(key, type);
            if (cached.isPresent()) {
                log.trace("[Redis] Load data from redis with key {}", key);
                return cached.get();
            }
        } catch (JacksonException e) {
            log.error("Invalid cached data, reload {}: {}", key, e.getMessage());
        } catch (DataAccessException e) {
            log.error("Redis is unavailable, skip cache {}: {}", key, e.getMessage());
            return loader.get();
        }

        T value = loader.get();
        if (value != null) {
            try {
                save(key, value, ttl, DEFAULT_JITTER_PERCENT);
            } catch (DataAccessException | JacksonException e) {
                log.error("Failed to write cache {}: {}", key, e.getMessage());
            }
        }

        return value;
    }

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

    public void delete(String key) {
        try {
            redis.delete(key);
        } catch (DataAccessException e) {
            log.error("Redis Failed to delete cache {}: {}", key, e.getMessage());
        }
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
