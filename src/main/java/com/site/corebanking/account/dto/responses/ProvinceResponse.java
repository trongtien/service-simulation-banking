package com.site.corebanking.account.dto.responses;

import com.site.corebanking.core.entities.ProvinceEntity;
import com.site.corebanking.core.enums.RegionEnum;

public record ProvinceResponse(String code, String name, RegionEnum region) {
    public static ProvinceResponse from(ProvinceEntity province) {
        return new ProvinceResponse(province.getCode(), province.getName(), province.getRegion());
    }
}
