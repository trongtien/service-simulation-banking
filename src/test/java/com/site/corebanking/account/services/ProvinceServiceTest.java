package com.site.corebanking.account.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import com.site.corebanking.account.caching.ProvinceCache;
import com.site.corebanking.account.dto.responses.ProvinceResponse;
import com.site.corebanking.account.services.impl.ProvinceServiceImpl;
import com.site.corebanking.core.entities.ProvinceEntity;
import com.site.corebanking.core.enums.RegionEnum;
import com.site.corebanking.core.repositories.ProvinceRepository;
import com.site.corebanking.core.services.RedisTemplateService;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ProvinceServiceTest {

    private static final String KEY = "province:all";
    private static final String JSON = "[{\"code\":\"01\",\"name\":\"Hà Nội\",\"region\":\"NORTH\"}]";
    private static final List<ProvinceResponse> PROVINCES = List
            .of(new ProvinceResponse("01", "Hà Nội", RegionEnum.NORTH));

    @Mock
    private ProvinceRepository provinceRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> redisValues;

    private ProvinceService provinceService;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(redisValues);
        RedisTemplateService redis = new RedisTemplateService(redisTemplate, JsonMapper.builder().build());
        provinceService = new ProvinceServiceImpl(provinceRepository, new ProvinceCache(redis));
    }

    @Test
    void cache_hit_does_not_query_database() {
        when(redisValues.get(KEY)).thenReturn(JSON);

        assertEquals(PROVINCES, provinceService.getAll());
        verifyNoInteractions(provinceRepository);
    }

    @Test
    void cache_miss_queries_database_and_saves_to_cache() {
        givenProvinceInDatabase();

        assertEquals(PROVINCES, provinceService.getAll());
        verify(redisValues).set(eq(KEY), eq(JSON), any(Duration.class));
    }

    @Test
    void redis_down_falls_back_to_database() {
        RedisConnectionFailureException down = new RedisConnectionFailureException("down");
        when(redisValues.get(KEY)).thenThrow(down);
        doThrow(down).when(redisValues).set(anyString(), anyString(), any(Duration.class));
        givenProvinceInDatabase();

        assertEquals(PROVINCES, provinceService.getAll());
    }

    @Test
    void invalid_cached_json_falls_back_to_database() {
        when(redisValues.get(KEY)).thenReturn("not json");
        givenProvinceInDatabase();

        assertEquals(PROVINCES, provinceService.getAll());
    }

    private void givenProvinceInDatabase() {
        when(provinceRepository.findAllByOrderByCodeAsc())
                .thenReturn(List.of(new ProvinceEntity("01", "Hà Nội", RegionEnum.NORTH)));
    }
}
