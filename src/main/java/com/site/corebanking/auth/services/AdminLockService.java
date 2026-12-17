package com.site.corebanking.auth.services;

public interface AdminLockService {
    void lock(String username, String actorUsername);

    void unlock(String username, String actorUsername);
}
