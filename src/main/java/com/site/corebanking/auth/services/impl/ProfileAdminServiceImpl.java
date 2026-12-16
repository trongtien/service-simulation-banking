package com.site.corebanking.auth.services.impl;

import org.springframework.stereotype.Service;

import com.site.corebanking.auth.constants.CacheKeyAdmin;
import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.auth.dto.responses.ProfileResponse;
import com.site.corebanking.auth.services.ProfileAdminService;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.repositories.AdminRepository;
import com.site.corebanking.core.services.RedisAsideService;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@AllArgsConstructor
public class ProfileAdminServiceImpl implements ProfileAdminService {
    private final RedisAsideService redisAsideService;
    private final AdminRepository adminRepository;

    @Override
    public ProfileResponse get(String username, RoleEnum role) {
        if (role == RoleEnum.USER) {
            throw new UnauthorizedException(MessageErrorAuth.INVALID_CREDENTIALS);
        }

        ProfileResponse profile = redisAsideService.getOrLoad(
                CacheKeyAdmin.PROFILE_PREFIX + username,
                ProfileResponse.class,
                CacheKeyAdmin.PROFILE_TTL,
                () -> loaderPorfileData(username)

        );

        return profile;
    }

    private ProfileResponse loaderPorfileData(String username) {
        return adminRepository.findActiveByUsername(username)
                .map(ProfileResponse::ofAdmin)
                .orElseThrow(() -> new UnauthorizedException(MessageErrorAuth.INVALID_CREDENTIALS));
    }
}
