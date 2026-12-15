package com.site.corebanking.core.security;

import java.util.List;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.repositories.AdminSessionRepository;
import com.site.corebanking.core.repositories.UserDeviceRepository;

import lombok.RequiredArgsConstructor;

/**
 * Chạy sau khi chữ ký và thời hạn của JWT đã hợp lệ: kiểm tra thêm trong DB để đăng xuất, khóa admin hay xóa
 * khách hàng có hiệu lực ngay, không phải chờ access token hết hạn. Đổi lại mỗi request tốn thêm 1 câu SELECT.
 */
@Component
@RequiredArgsConstructor
public class SessionJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final AdminSessionRepository adminSessionRepository;
    private final UserDeviceRepository userDeviceRepository;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        RoleEnum role = RoleEnum.valueOf(jwt.getClaimAsString(AccessTokenIssuer.CLAIM_ROLE));
        String sessionId = jwt.getClaimAsString(AccessTokenIssuer.CLAIM_SESSION_ID);
        // Token admin phát hành trước khi có admin_sessions không có sid
        boolean active = sessionId != null && switch (role) {
            case ADMIN -> adminSessionRepository.existsActiveSession(Long.valueOf(sessionId));
            case USER -> userDeviceRepository.existsActiveSession(Long.valueOf(sessionId));
        };
        if (!active) {
            throw new InvalidBearerTokenException("Session is no longer active");
        }

        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)), jwt.getSubject());
    }
}
