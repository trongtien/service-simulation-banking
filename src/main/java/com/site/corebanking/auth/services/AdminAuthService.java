package com.site.corebanking.auth.services;

import com.site.corebanking.auth.dto.requests.AdminLoginRequest;
import com.site.corebanking.auth.dto.responses.TokenResponse;

public interface AdminAuthService {
    TokenResponse login(AdminLoginRequest request);

    TokenResponse refresh(String refreshToken);

    void logout(Long sessionId);
}
