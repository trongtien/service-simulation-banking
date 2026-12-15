package com.site.corebanking.report.services;

import java.util.List;

import com.site.corebanking.report.dto.responses.TotalCustomerByProvinceResponse;

public interface TotalCustomerByProvinceService {
    List<TotalCustomerByProvinceResponse> execute();
}
