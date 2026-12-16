package com.site.corebanking.auth.services.impl;

import org.springframework.stereotype.Service;

import com.site.corebanking.auth.constants.CacheKeyCustomer;
import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.auth.dto.responses.ProfileResponse;
import com.site.corebanking.auth.services.ProfileCustomerService;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.repositories.UserRepository;
import com.site.corebanking.core.services.RedisAsideService;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@AllArgsConstructor
public class ProfileCustomerServiceImpl implements ProfileCustomerService {
    private final RedisAsideService redisAsideService;
    private final UserRepository userRepository;

    @Override
    public ProfileResponse get(String cusNo) {

        ProfileResponse profile = redisAsideService.getOrLoad(
                CacheKeyCustomer.PROFILE_PREFIX + cusNo,
                ProfileResponse.class,
                CacheKeyCustomer.PROFILE_TTL,
                () -> loaderPorfileData(cusNo)

        );

        return profile;
    }

    private ProfileResponse loaderPorfileData(String cusNo) {
        return userRepository.findActiveByCusNo(cusNo)
                .map(ProfileResponse::from)
                .orElseThrow(() -> new UnauthorizedException(MessageErrorAuth.INVALID_CREDENTIALS));
    }
}
