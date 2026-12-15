package com.site.corebanking.core.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param jwtSecret       khóa ký access token (HS512), tối thiểu 64 byte; để trống thì sinh ngẫu nhiên mỗi lần chạy
 * @param accessTokenTtl  thời hạn access token
 * @param refreshTokenTtl thời hạn tối đa của 1 phiên khách hàng, tính từ lúc đăng nhập
 * @param adminRefreshTokenTtl thời hạn tối đa của 1 phiên admin, tính từ lúc đăng nhập
 * @param adminUsername   admin đầu tiên, chỉ dùng khi bảng admins còn trống
 * @param adminPassword   mật khẩu của admin đầu tiên
 */
@ConfigurationProperties("app.auth")
public record AuthProperties(
        String jwtSecret,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        Duration adminRefreshTokenTtl,
        String adminUsername,
        String adminPassword) {
}
