package com.site.corebanking.account.services;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.site.corebanking.auth.constants.CacheKeyCustomer;
import com.site.corebanking.core.services.RedisAsideService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ProfileCustomerChanedListernerService {
    private final RedisAsideService redisAsideService;

    @TransactionalEventListener
    public void onProfileChanged(CacheKeyCustomer.ProfileChangeEvent event) {
        redisAsideService.delete(CacheKeyCustomer.PROFILE_PREFIX + event.cusNo());
    }
}
