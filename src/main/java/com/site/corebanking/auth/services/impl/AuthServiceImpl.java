package com.site.corebanking.auth.services.impl;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.auth.constants.CredentialRules;
import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.auth.dto.requests.LoginRequest;
import com.site.corebanking.auth.dto.requests.RegisterRequest;
import com.site.corebanking.auth.dto.responses.ProfileResponse;
import com.site.corebanking.auth.dto.responses.TokenResponse;
import com.site.corebanking.auth.services.AuthService;
import com.site.corebanking.auth.services.PasswordVerifier;
import com.site.corebanking.auth.services.RefreshTokens;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.entities.UserDeviceEntity;
import com.site.corebanking.core.entities.UserEntity;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.repositories.CustomerRepository;
import com.site.corebanking.core.repositories.UserDeviceRepository;
import com.site.corebanking.core.repositories.UserRepository;
import com.site.corebanking.core.security.AccessTokenIssuer;
import com.site.corebanking.core.security.AuthProperties;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final UserDeviceRepository userDeviceRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordVerifier passwordVerifier;
    private final AccessTokenIssuer accessTokenIssuer;
    private final AuthProperties authProperties;

    @Override
    @Transactional
    public ProfileResponse register(RegisterRequest request) {
        // Một thông báo chung cho mọi trường hợp không khớp, để không dò được từng thông tin của khách hàng
        CustomerEntity customer = customerRepository.findActiveByCusNoForUpdate(request.cusNo())
                .filter(found -> found.getCccd().equals(request.cccd()) && found.getPhone().equals(request.phone()))
                .orElseThrow(() -> new BusinessException(MessageErrorAuth.CUSTOMER_INFO_MISMATCH));

        if (userRepository.existsByCustomerCusNo(customer.getCusNo())) {
            throw new BusinessException(MessageErrorAuth.CUSTOMER_ALREADY_REGISTERED);
        }

        String username = CredentialRules.normalizeUsername(request.username());
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException(MessageErrorAuth.USERNAME_EXISTS);
        }

        UserEntity user = new UserEntity();
        user.setCustomer(customer);
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        try {
            return ProfileResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            // Dòng khách hàng đang bị khóa nên chỉ còn khả năng 2 khách hàng đăng ký cùng username một lúc
            throw new BusinessException(MessageErrorAuth.USERNAME_EXISTS);
        }
    }

    @Override
    @Transactional
    public TokenResponse login(LoginRequest request) {
        Optional<UserEntity> found = userRepository.findActiveByUsername(CredentialRules.normalizeUsername(request.username()));
        passwordVerifier.verify(request.password(), found.map(UserEntity::getPasswordHash));
        UserEntity user = found.orElseThrow();

        String refreshToken = RefreshTokens.generate();
        UserDeviceEntity session = new UserDeviceEntity();
        session.setCusNo(user.getCustomer().getCusNo());
        session.setOsType(request.osType());
        session.setRefreshTokenHash(RefreshTokens.hash(refreshToken));
        userDeviceRepository.save(session);

        return issueTokens(user, session, refreshToken);
    }

    @Override
    @Transactional
    public TokenResponse refresh(String refreshToken) {
        LocalDateTime oldestValidLogin = LocalDateTime.now().minus(authProperties.refreshTokenTtl());
        UserDeviceEntity session = userDeviceRepository
                .findByRefreshTokenHashForUpdate(RefreshTokens.hash(refreshToken))
                .filter(found -> found.getCreatedAt().isAfter(oldestValidLogin))
                .orElseThrow(() -> new UnauthorizedException(MessageErrorAuth.INVALID_REFRESH_TOKEN));
        UserEntity user = userRepository.findActiveByCusNo(session.getCusNo())
                .orElseThrow(() -> new UnauthorizedException(MessageErrorAuth.INVALID_REFRESH_TOKEN));

        String newRefreshToken = RefreshTokens.generate();
        session.setRefreshTokenHash(RefreshTokens.hash(newRefreshToken));

        return issueTokens(user, session, newRefreshToken);
    }

    @Override
    @Transactional
    public void logout(Long sessionId) {
        userDeviceRepository.findById(sessionId).ifPresent(session -> session.setRefreshTokenHash(null));
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileResponse getProfile(String username, RoleEnum role) {
        return switch (role) {
            case ADMIN -> ProfileResponse.ofAdmin(username);
            case USER -> userRepository.findActiveByUsername(username)
                    .map(ProfileResponse::from)
                    .orElseThrow(() -> new UnauthorizedException(MessageErrorAuth.INVALID_CREDENTIALS));
        };
    }

    private TokenResponse issueTokens(UserEntity user, UserDeviceEntity session, String refreshToken) {
        String accessToken = accessTokenIssuer.issue(user.getUsername(), RoleEnum.USER, session.getId());
        return TokenResponse.bearer(accessToken, authProperties.accessTokenTtl(), refreshToken);
    }
}
