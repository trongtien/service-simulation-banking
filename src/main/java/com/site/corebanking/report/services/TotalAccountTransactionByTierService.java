package com.site.corebanking.report.services;

import java.util.List;

import com.site.corebanking.report.dto.responses.TotalAccountTransactionByTierResponse;
public interface TotalAccountTransactionByTierService {
    List<TotalAccountTransactionByTierResponse> execute();
}
