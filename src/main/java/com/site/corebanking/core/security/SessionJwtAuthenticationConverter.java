package com.site.corebanking.core.security;

import java.util.List;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.site.corebanking.core.constants.CacheSessionKeyAdmin;
import com.site.corebanking.core.constants.CacheSessionKeyCustomer;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.repositories.AdminDeviceRepository;
import com.site.corebanking.core.repositories.UserDeviceRepository;
import com.site.corebanking.core.services.RedisAsideService;

import lombok.RequiredArgsConstructor;

/**
 * Chạy sau khi chữ ký và thời hạn của JWT đã hợp lệ: kiểm tra thêm phiên đăng
 * nhập để đăng xuất, khóa admin hay xóa khách hàng có hiệu lực ngay, không chờ
 * access token hết hạn. Phiên được lưu ở Redis, key bị xóa sau khi commit
 * (RedisSessionListener). Sửa thẳng trong DB thì chậm tối đa bằng thời hạn key.
 */
@Component
@RequiredArgsConstructor
public class SessionJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final AdminDeviceRepository adminDeviceRepository;
    private final UserDeviceRepository userDeviceRepository;
    private final RedisAsideService redisAsideService;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        RoleEnum role = RoleEnum.valueOf(jwt.getClaimAsString(AccessTokenIssuer.CLAIM_ROLE));
        String sessionId = jwt.getClaimAsString(AccessTokenIssuer.CLAIM_SESSION_ID);

        // Token admin phát hành trước khi có admin_devices không có sid
        boolean active = sessionId != null && switch (role) {
            /*
             * Đọc Redis trước để giảm số lần gọi DB
            */
            case ADMIN -> isCheckActiveSessionAdmin(sessionId);
            case USER -> isCheckActiveSessionCustomer(sessionId);
        };

        if (!active) {
            throw new InvalidBearerTokenException("Session is no longer active");
        }

        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)), jwt.getSubject());
    }

    private boolean isCheckActiveSessionCustomer(String sessionId) {
        Long sessionConvertLong = Long.valueOf(sessionId);
        return redisAsideService.getOrLoad(
            CacheSessionKeyCustomer.getSessionPrefix(sessionConvertLong),
            Boolean.class,
            CacheSessionKeyCustomer.SESSION_CUSTOMER_TTL,
            () -> userDeviceRepository.existsActiveSession(sessionConvertLong)
        );
    }

    private boolean isCheckActiveSessionAdmin(String sessionId) {
        Long sessionConvertLong = Long.valueOf(sessionId);
        return redisAsideService.getOrLoad(
            CacheSessionKeyAdmin.getSessionPrefix(sessionConvertLong),
            Boolean.class,
            CacheSessionKeyAdmin.SESSION_ADMIN_TTL,
            () -> adminDeviceRepository.existsActiveSession(sessionConvertLong)
        );
    }
}
