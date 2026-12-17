package com.site.corebanking.core.constants;
import java.time.Duration;

public final class CacheSessionKeyAdmin {
    private static final String SESSION_ADMIN_REFIX = "session:admin:";
    public static final Duration SESSION_ADMIN_TTL = Duration.ofSeconds(30);

    public final static String getSessionPrefix(Long sessionId) {
        return SESSION_ADMIN_REFIX + sessionId;
    }

    public record RevokeSessionEvent(Long sessionId) {
    }
}
