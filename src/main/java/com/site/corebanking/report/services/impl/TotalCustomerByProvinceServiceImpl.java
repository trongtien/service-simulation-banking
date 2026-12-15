package com.site.corebanking.report.services.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.core.repositories.SummaryCustomerByProvinceRepository;
import com.site.corebanking.report.dto.responses.TotalCustomerByProvinceResponse;
import com.site.corebanking.report.services.TotalCustomerByProvinceService;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class TotalCustomerByProvinceServiceImpl implements TotalCustomerByProvinceService {
    private final SummaryCustomerByProvinceRepository summaryCustomerByProvinceRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TotalCustomerByProvinceResponse> execute() {
        return summaryCustomerByProvinceRepository.execute().stream()
                .map(view -> new TotalCustomerByProvinceResponse(view.getRegion(), view.getProvinceCode(),
                        view.getProvinceName(), view.getCustomerCount()))
                .toList();
    }
}
