package com.site.corebanking.auth.constants;

import java.util.Locale;

public interface CredentialRules {
    String USERNAME_REGEX = "^[A-Za-z0-9._]{4,50}$";
    String USERNAME_MESSAGE = "Username must be 4-50 characters: letters, digits, '.' or '_'";

    /** Chỉ nhận ASCII vì bcrypt giới hạn 72 byte, trong khi 1 chữ tiếng Việt có dấu chiếm 2-3 byte. */
    String PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,72}$";
    String PASSWORD_MESSAGE = "Password must be 8-72 characters without spaces or accents, with at least 1 letter and 1 digit";

    static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
