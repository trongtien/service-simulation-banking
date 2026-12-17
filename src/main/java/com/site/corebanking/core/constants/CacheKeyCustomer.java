package com.site.corebanking.core.constants;
import java.time.Duration;

public final class CacheKeyCustomer {
    public static final String SESSION_CUSTOMER_REFIX = "session:customer:";
    public static final Duration SESSION_CUSTOMER_TTL = Duration.ofMinutes(15);
}
