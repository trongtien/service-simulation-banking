package com.site.corebanking.core.security;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.core.constants.CacheSessionKeyAdmin;
import com.site.corebanking.core.constants.CacheSessionKeyCustomer;
import com.site.corebanking.core.repositories.AdminDeviceRepository;
import com.site.corebanking.core.repositories.UserDeviceRepository;

import lombok.RequiredArgsConstructor;

/**
 * Đăng xuất mọi thiết bị của một người: kết thúc phiên trong DB, key trong Redis
 * được RedisSessionListener xóa sau khi commit. Chỉ xóa key thì không đủ, vì
 * request sau đọc lại DB vẫn thấy phiên còn hiệu lực.
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class SessionRevokeService {

    private final UserDeviceRepository userDeviceRepository;
    private final AdminDeviceRepository adminDeviceRepository;
    private final ApplicationEventPublisher eventPublisher;

    public void revokeCustomerSessions(String cusNo) {
        userDeviceRepository.findActiveSessionsForUpdate(cusNo).forEach(session -> {
            session.setRefreshTokenHash(null);
            eventPublisher.publishEvent(new CacheSessionKeyCustomer.RevokeSessionEvent(session.getId()));
        });
    }

    public void revokeAdminSessions(Long adminId) {
        adminDeviceRepository.findActiveSessionsForUpdate(adminId).forEach(session -> {
            session.setRefreshTokenHash(null);
            eventPublisher.publishEvent(new CacheSessionKeyAdmin.RevokeSessionEvent(session.getId()));
        });
    }
}
