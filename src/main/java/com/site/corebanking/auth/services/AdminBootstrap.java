package com.site.corebanking.auth.services;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.site.corebanking.auth.constants.CredentialRules;
import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.repositories.AdminRepository;
import com.site.corebanking.core.security.AuthProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Tạo admin đầu tiên từ ADMIN_USERNAME / ADMIN_PASSWORD khi bảng admins còn
 * trống.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties authProperties;

    @Override
    public void run(ApplicationArguments args) {
        if (adminRepository.count() > 0) {
            return;
        }

        String username = authProperties.adminUsername();
        String password = authProperties.adminPassword();
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            log.warn("There is no admin yet, so nobody can use the admin APIs. "
                    + "Set ADMIN_USERNAME and ADMIN_PASSWORD, then restart to create the first one");
            return;
        }
        if (!username.matches(CredentialRules.USERNAME_REGEX)) {
            throw new IllegalStateException("ADMIN_USERNAME: " + CredentialRules.USERNAME_MESSAGE);
        }
        if (!password.matches(CredentialRules.PASSWORD_REGEX)) {
            throw new IllegalStateException("ADMIN_PASSWORD: " + CredentialRules.PASSWORD_MESSAGE);
        }

        AdminEntity admin = new AdminEntity();
        admin.setUsername(CredentialRules.normalizeUsername(username));
        admin.setPasswordHash(passwordEncoder.encode(password));
        adminRepository.save(admin);
        log.info("Created the first admin '{}'", admin.getUsername());
    }
}
