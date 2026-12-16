package com.site.corebanking.core.services;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.security.AccessTokenIssuer;

@Service
public class DataScopeService {

    private static final String ADMIN_AUTHORITY = "ROLE_" + RoleEnum.ADMIN;

    public String ownerCusNo(Authentication authentication) {
        if (AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains(ADMIN_AUTHORITY)) {
            return null;
        }

        String cusNo = authentication.getPrincipal() instanceof Jwt jwt
                ? jwt.getClaimAsString(AccessTokenIssuer.CLAIM_CUS_NO)
                : null;

        if (cusNo == null) {
            throw new UnauthorizedException(MessageResponseCommon.RESPONSE_UNAUTHORIZED);
        }
        return cusNo;
    }
}
