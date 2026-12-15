package com.site.corebanking.report.dto.responses;

import com.site.corebanking.core.enums.RegionEnum;

public interface TotalCustomerByProvinceResponse {
    RegionEnum getRegion();

    String getProvinceCode();

    String getProvinceName();

    long getCustomerCount();
}
