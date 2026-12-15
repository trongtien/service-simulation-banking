package com.site.corebanking.report.dto.responses;

import com.site.corebanking.core.enums.RegionEnum;

public record TotalCustomerByProvinceResponse(
        RegionEnum region,
        String provinceCode,
        String provinceName,
        long customerCount) {
}
