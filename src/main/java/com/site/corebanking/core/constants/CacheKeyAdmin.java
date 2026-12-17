package com.site.corebanking.core.constants;
import java.time.Duration;

public final class CacheKeyAdmin {
    public static final String SESSION_ADMIN_REFIX = "session:admin:";
    public static final Duration SESSION_ADMIN_TTL = Duration.ofMillis(30);
}
