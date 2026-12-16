package com.site.corebanking.auth.services;

import com.site.corebanking.auth.dto.responses.ProfileResponse;

public interface ProfileCustomerService {
    ProfileResponse get(String cusNo);
}
