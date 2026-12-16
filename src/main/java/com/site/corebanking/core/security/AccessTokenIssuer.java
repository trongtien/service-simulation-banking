package com.site.corebanking.core.security;

import java.time.Instant;

import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import com.site.corebanking.core.enums.RoleEnum;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AccessTokenIssuer {

    public static final String ISSUER = "mini-core-banking-api";
    public static final String CLAIM_ROLE = "role";
    /** Chỉ có với USER. */
    public static final String CLAIM_CUS_NO = "cusNo";
    /**
     * Id phiên đăng nhập: user_devices.id với USER, admin_devices.id với ADMIN.
     */
    public static final String CLAIM_SESSION_ID = "sid";

    private final JwtEncoder jwtEncoder;
    private final AuthProperties authProperties;

    public String issue(String username, String cusNo, RoleEnum role, Long sessionId) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(username)
                .issuedAt(now)
                .expiresAt(now.plus(authProperties.accessTokenTtl()))
                .claim(CLAIM_ROLE, role.name())
                .claim(CLAIM_SESSION_ID, sessionId.toString());
        if (cusNo != null) {
            claims.claim(CLAIM_CUS_NO, cusNo);
        }

        return jwtEncoder.encode(JwtEncoderParameters.from(claims.build())).getTokenValue();
    }
}
