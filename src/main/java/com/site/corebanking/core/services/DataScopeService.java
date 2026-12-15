package com.site.corebanking.core.services;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Service;

import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.repositories.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DataScopeService {

    private static final String ADMIN_AUTHORITY = "ROLE_" + RoleEnum.ADMIN;

    private final UserRepository userRepository;

    public String ownerCusNo(Authentication authentication) {
        if (AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains(ADMIN_AUTHORITY)) {
            return null;
        }

        return userRepository.findActiveByUsername(authentication.getName())
                .map(user -> user.getCustomer().getCusNo())
                .orElseThrow(() -> new UnauthorizedException(MessageResponseCommon.RESPONSE_UNAUTHORIZED));
    }
}
