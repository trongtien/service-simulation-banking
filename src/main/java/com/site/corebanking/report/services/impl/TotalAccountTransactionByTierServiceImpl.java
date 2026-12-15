package com.site.corebanking.report.services.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.core.repositories.SummaryTotalAccountTransactionByTierRepository;
import com.site.corebanking.report.dto.responses.TotalAccountTransactionByTierResponse;
import com.site.corebanking.report.services.TotalAccountTransactionByTierService;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class TotalAccountTransactionByTierServiceImpl implements TotalAccountTransactionByTierService {
    private final SummaryTotalAccountTransactionByTierRepository summaryTotalAccountTransactionByTierRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TotalAccountTransactionByTierResponse> execute() {
        return summaryTotalAccountTransactionByTierRepository.execute().stream()
                .map(view -> new TotalAccountTransactionByTierResponse(view.getTier(), view.getAccountCount(),
                        view.getTotalBalance(), view.getTransactionCount()))
                .toList();
    }
}
