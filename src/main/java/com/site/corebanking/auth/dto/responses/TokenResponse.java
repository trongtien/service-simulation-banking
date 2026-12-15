package com.site.corebanking.auth.dto.responses;

import java.time.Duration;

import io.swagger.v3.oas.annotations.media.Schema;

public record TokenResponse(
        @Schema(description = "JWT, gửi kèm mỗi request ở header Authorization: Bearer <accessToken>")
        String accessToken,

        @Schema(example = "Bearer")
        String tokenType,

        @Schema(description = "Số giây còn hiệu lực của access token", example = "900")
        long expiresIn,

        @Schema(description = "Dùng được 1 lần: mỗi lần refresh trả refresh token mới")
        String refreshToken) {

    public static TokenResponse bearer(String accessToken, Duration accessTokenTtl, String refreshToken) {
        return new TokenResponse(accessToken, "Bearer", accessTokenTtl.toSeconds(), refreshToken);
    }
}
