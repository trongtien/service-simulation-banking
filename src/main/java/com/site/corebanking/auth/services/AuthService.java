package com.site.corebanking.auth.services;

import com.site.corebanking.auth.dto.requests.LoginRequest;
import com.site.corebanking.auth.dto.requests.RegisterRequest;
import com.site.corebanking.auth.dto.responses.ProfileResponse;
import com.site.corebanking.auth.dto.responses.TokenResponse;
import com.site.corebanking.core.enums.RoleEnum;

public interface AuthService {
    ProfileResponse register(RegisterRequest request);

    TokenResponse login(LoginRequest request);

    TokenResponse refresh(String refreshToken);

    void logout(Long sessionId);

    ProfileResponse getProfile(String username, RoleEnum role);
}
