package com.site.corebanking.core.security;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.site.corebanking.core.constants.CacheSessionKeyAdmin;
import com.site.corebanking.core.constants.CacheSessionKeyCustomer;
import com.site.corebanking.core.services.RedisAsideService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class RedisSessionListener {
    private final RedisAsideService redisAsideService;

    @TransactionalEventListener
    public void onSessionDeviceCustomerChange(CacheSessionKeyCustomer.RevokeSessionEvent revokeSessionEvent) {
        String key = CacheSessionKeyCustomer.getSessionPrefix(revokeSessionEvent.sessionId());
        redisAsideService.delete(key);
    }

    @TransactionalEventListener
    public void onSessionDeviceAdminChange(CacheSessionKeyAdmin.RevokeSessionEvent revokeSessionEvent) {
        String key = CacheSessionKeyAdmin.getSessionPrefix(revokeSessionEvent.sessionId());
        redisAsideService.delete(key);
    }
}
