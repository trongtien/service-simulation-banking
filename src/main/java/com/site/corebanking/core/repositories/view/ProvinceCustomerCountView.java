package com.site.corebanking.core.repositories.view;

import com.site.corebanking.core.enums.RegionEnum;

/** 1 dòng kết quả của CustomerRepository.countByProvince. */
public interface ProvinceCustomerCountView {
    String getProvinceCode();

    String getProvinceName();

    RegionEnum getRegion();

    long getCustomerCount();
}
