package com.site.corebanking.auth.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import com.site.corebanking.auth.constants.CacheKeyAdmin;
import com.site.corebanking.core.services.RedisAsideService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProfileAdminChangedListenerService {
    private final RedisAsideService redisAsideService;

    @TransactionalEventListener
    public void onProfileChanged(CacheKeyAdmin.ProfileChangeEvent event) {
        redisAsideService.delete(CacheKeyAdmin.PROFILE_PREFIX + event.username());
    }
}
