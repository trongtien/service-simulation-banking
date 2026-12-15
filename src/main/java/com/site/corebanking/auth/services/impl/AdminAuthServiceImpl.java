package com.site.corebanking.auth.services.impl;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.auth.constants.CredentialRules;
import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.auth.dto.requests.AdminLoginRequest;
import com.site.corebanking.auth.dto.responses.TokenResponse;
import com.site.corebanking.auth.services.AdminAuthService;
import com.site.corebanking.auth.services.PasswordVerifier;
import com.site.corebanking.auth.services.RefreshTokens;
import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.entities.AdminSessionEntity;
import com.site.corebanking.core.enums.AdminStatusEnum;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.repositories.AdminRepository;
import com.site.corebanking.core.repositories.AdminSessionRepository;
import com.site.corebanking.core.security.AccessTokenIssuer;
import com.site.corebanking.core.security.AuthProperties;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminAuthServiceImpl implements AdminAuthService {

    private final AdminRepository adminRepository;
    private final AdminSessionRepository adminSessionRepository;
    private final PasswordVerifier passwordVerifier;
    private final AccessTokenIssuer accessTokenIssuer;
    private final AuthProperties authProperties;

    @Override
    @Transactional
    public TokenResponse login(AdminLoginRequest request) {
        Optional<AdminEntity> found = adminRepository.findByUsernameAndAdminStatus(
                CredentialRules.normalizeUsername(request.username()), AdminStatusEnum.ACTIVE);
        passwordVerifier.verify(request.password(), found.map(AdminEntity::getPasswordHash));

        String refreshToken = RefreshTokens.generate();
        AdminSessionEntity session = new AdminSessionEntity();
        session.setAdmin(found.orElseThrow());
        session.setRefreshTokenHash(RefreshTokens.hash(refreshToken));
        adminSessionRepository.save(session);

        return issueTokens(session, refreshToken);
    }

    @Override
    @Transactional
    public TokenResponse refresh(String refreshToken) {
        LocalDateTime oldestValidLogin = LocalDateTime.now().minus(authProperties.adminRefreshTokenTtl());
        AdminSessionEntity session = adminSessionRepository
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
        adminSessionRepository.findById(sessionId).ifPresent(session -> session.setRefreshTokenHash(null));
    }

    private TokenResponse issueTokens(AdminSessionEntity session, String refreshToken) {
        String accessToken = accessTokenIssuer.issue(session.getAdmin().getUsername(), RoleEnum.ADMIN,
                session.getId());
        return TokenResponse.bearer(accessToken, authProperties.accessTokenTtl(), refreshToken);
    }
}
