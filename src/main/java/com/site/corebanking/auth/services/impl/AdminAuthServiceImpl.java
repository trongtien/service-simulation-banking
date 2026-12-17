package com.site.corebanking.auth.services.impl;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.auth.constants.CredentialRules;
import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.auth.dto.requests.AdminLoginRequest;
import com.site.corebanking.auth.dto.responses.TokenResponse;
import com.site.corebanking.auth.services.AdminAuthService;
import com.site.corebanking.auth.services.PasswordVerifier;
import com.site.corebanking.auth.services.RefreshTokens;
import com.site.corebanking.core.constants.CacheSessionKeyAdmin;
import com.site.corebanking.core.entities.AdminDeviceEntity;
import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.enums.AdminStatusEnum;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.repositories.AdminDeviceRepository;
import com.site.corebanking.core.repositories.AdminRepository;
import com.site.corebanking.core.security.AccessTokenIssuer;
import com.site.corebanking.core.security.AuthProperties;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminAuthServiceImpl implements AdminAuthService {

    private final AdminRepository adminRepository;
    private final AdminDeviceRepository adminDeviceRepository;
    private final PasswordVerifier passwordVerifier;
    private final AccessTokenIssuer accessTokenIssuer;
    private final AuthProperties authProperties;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public TokenResponse login(AdminLoginRequest request) {
        Optional<AdminEntity> found = adminRepository.findByUsernameAndAdminStatus(
                CredentialRules.normalizeUsername(request.username()), AdminStatusEnum.ACTIVE);
        passwordVerifier.verify(request.password(), found.map(AdminEntity::getPasswordHash));

        String refreshToken = RefreshTokens.generate();
        AdminDeviceEntity session = new AdminDeviceEntity();
        session.setAdmin(found.orElseThrow());
        session.setOsType(request.osType());
        session.setRefreshTokenHash(RefreshTokens.hash(refreshToken));
        adminDeviceRepository.save(session);

        return issueTokens(session, refreshToken);
    }

    @Override
    @Transactional
    public TokenResponse refresh(String refreshToken) {
        LocalDateTime oldestValidLogin = LocalDateTime.now().minus(authProperties.adminRefreshTokenTtl());
        AdminDeviceEntity session = adminDeviceRepository
                .findByRefreshTokenHashForUpdate(RefreshTokens.hash(refreshToken))
                .filter(found -> found.getCreatedAt().isAfter(oldestValidLogin))
                .filter(found -> found.getAdmin().getAdminStatus() == AdminStatusEnum.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException(MessageErrorAuth.INVALID_REFRESH_TOKEN));

        String newRefreshToken = RefreshTokens.generate();
        session.setRefreshTokenHash(RefreshTokens.hash(newRefreshToken));

        return issueTokens(session, newRefreshToken);
    }

    @Override
    @Transactional
    public void logout(Long sessionId) {
        adminDeviceRepository.findById(sessionId).ifPresent(session -> session.setRefreshTokenHash(null));
        eventPublisher.publishEvent(new CacheSessionKeyAdmin.RevokeSessionEvent(sessionId));
    }

    private TokenResponse issueTokens(AdminDeviceEntity session, String refreshToken) {
        String accessToken = accessTokenIssuer.issue(session.getAdmin().getUsername(), null, RoleEnum.ADMIN,
                session.getId());
        return TokenResponse.bearer(accessToken, authProperties.accessTokenTtl(), refreshToken);
    }
}
