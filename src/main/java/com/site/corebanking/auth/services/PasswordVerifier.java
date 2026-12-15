package com.site.corebanking.auth.services;

import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.site.corebanking.auth.constants.MessageErrorAuth;
import com.site.corebanking.core.exception.UnauthorizedException;

@Component
public class PasswordVerifier {

    private final PasswordEncoder passwordEncoder;
    private final String unknownUserHash;

    public PasswordVerifier(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
        this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Username không tồn tại vẫn chạy bcrypt và trả cùng một lỗi như sai mật khẩu, để không dò được username nào có
     * thật qua nội dung hay thời gian phản hồi.
     */
    public void verify(String rawPassword, Optional<String> passwordHash) {
        boolean matches = passwordEncoder.matches(rawPassword, passwordHash.orElse(unknownUserHash));
        if (passwordHash.isEmpty() || !matches) {
            throw new UnauthorizedException(MessageErrorAuth.INVALID_CREDENTIALS);
        }
    }
}
