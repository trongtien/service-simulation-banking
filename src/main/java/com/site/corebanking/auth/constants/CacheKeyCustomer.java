package com.site.corebanking.auth.constants;

import java.time.Duration;

public final class CacheKeyCustomer {
    public static final String PROFILE_PREFIX = "profile:user:";
    public static final Duration PROFILE_TTL = Duration.ofMinutes(5);

    public static record ProfileChangeEvent(String cusNo) {
    }
}
