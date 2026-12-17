package com.site.corebanking.auth.services.impl;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.auth.constants.CacheKeyAdmin;
import com.site.corebanking.auth.constants.CredentialRules;
import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.auth.services.AdminLockService;
import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.enums.AdminStatusEnum;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AdminRepository;
import com.site.corebanking.core.security.SessionRevokeService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminLockServiceImpl implements AdminLockService {

    private final AdminRepository adminRepository;
    private final SessionRevokeService sessionRevokeService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public void lock(String username, String actorUsername) {
        AdminEntity admin = findForUpdate(username);
        if (admin.getUsername().equals(actorUsername)) {
            throw new UnprocessableEntityException(MessageErrorAuth.CANNOT_LOCK_SELF);
        }

        admin.setAdminStatus(AdminStatusEnum.LOCKED);
        sessionRevokeService.revokeAdminSessions(admin.getId());
        eventPublisher.publishEvent(new CacheKeyAdmin.ProfileChangeEvent(admin.getUsername()));
        log.info("Admin '{}' was locked by '{}'", admin.getUsername(), actorUsername);
    }

    @Override
    @Transactional
    public void unlock(String username, String actorUsername) {
        AdminEntity admin = findForUpdate(username);
        admin.setAdminStatus(AdminStatusEnum.ACTIVE);
        eventPublisher.publishEvent(new CacheKeyAdmin.ProfileChangeEvent(admin.getUsername()));
        log.info("Admin '{}' was unlocked by '{}'", admin.getUsername(), actorUsername);
    }

    private AdminEntity findForUpdate(String username) {
        return adminRepository.findByUsernameForUpdate(CredentialRules.normalizeUsername(username))
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorAuth.ADMIN_NOT_FOUND));
    }
}
