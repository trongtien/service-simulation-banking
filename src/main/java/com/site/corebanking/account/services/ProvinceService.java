package com.site.corebanking.account.services;

import java.util.List;

import com.site.corebanking.account.dto.responses.ProvinceResponse;

public interface ProvinceService {
    List<ProvinceResponse> getAll();
}
