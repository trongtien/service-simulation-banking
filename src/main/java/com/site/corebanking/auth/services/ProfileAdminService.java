package com.site.corebanking.auth.services;

import com.site.corebanking.auth.dto.responses.ProfileResponse;
import com.site.corebanking.core.enums.RoleEnum;

public interface ProfileAdminService {
    ProfileResponse get(String username, RoleEnum role);
}
