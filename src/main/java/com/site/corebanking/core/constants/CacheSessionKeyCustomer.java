package com.site.corebanking.core.constants;
import java.time.Duration;

public final class CacheSessionKeyCustomer {
    private static final String SESSION_CUSTOMER_REFIX = "session:customer:";
    public static final Duration SESSION_CUSTOMER_TTL = Duration.ofSeconds(30);


    public final static String getSessionPrefix(Long sessionId) {
        return SESSION_CUSTOMER_REFIX + sessionId;
    }

    public record RevokeSessionEvent(Long sessionId) {

    }
}
