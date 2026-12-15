package com.site.corebanking.report.services.impl;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.core.enums.AccountTierEnum;
import com.site.corebanking.core.enums.RegionEnum;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.CustomerRepository;
import com.site.corebanking.core.repositories.view.AccountTierCountView;
import com.site.corebanking.core.repositories.view.ProvinceCustomerCountView;
import com.site.corebanking.report.dto.responses.AccountTierStatisticsResponse;
import com.site.corebanking.report.dto.responses.AccountTierStatisticsResponse.TierStatistics;
import com.site.corebanking.report.dto.responses.CustomerLocationStatisticsResponse;
import com.site.corebanking.report.dto.responses.CustomerLocationStatisticsResponse.ProvinceStatistics;
import com.site.corebanking.report.dto.responses.CustomerLocationStatisticsResponse.RegionStatistics;
import com.site.corebanking.report.services.StatisticsService;

import lombok.RequiredArgsConstructor;

/**
 * Đếm / gom nhóm chạy hết trong DB (1 query mỗi API); service chỉ bổ sung nhóm
 * rỗng và tính tổng.
 */
@Service
@RequiredArgsConstructor
public class StatisticsServiceImpl implements StatisticsService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;

    @Override
    @Transactional(readOnly = true)
    public AccountTierStatisticsResponse accountsByTier() {
        Map<AccountTierEnum, AccountTierCountView> counts = accountRepository
                .countByTier(AccountTierEnum.MEDIUM.getMinBalance(), AccountTierEnum.HIGH.getMinBalance())
                .stream()
                .collect(Collectors.toMap(row -> AccountTierEnum.valueOf(row.getTier()), Function.identity()));

        List<TierStatistics> tiers = Arrays.stream(AccountTierEnum.values())
                .map(tier -> {
                    AccountTierCountView row = counts.get(tier);
                    return row == null
                            ? TierStatistics.of(tier, 0, 0)
                            : TierStatistics.of(tier, row.getAccountCount(), row.getTransactionCount());
                })
                .toList();

        return AccountTierStatisticsResponse.of(tiers);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerLocationStatisticsResponse customersByLocation() {
        // Query đã sắp tỉnh đông nhất trước; gom theo vùng vẫn giữ thứ tự đó
        Map<RegionEnum, List<ProvinceStatistics>> provincesByRegion = customerRepository.countByProvince().stream()
                .collect(Collectors.groupingBy(ProvinceCustomerCountView::getRegion,
                        () -> new EnumMap<>(RegionEnum.class),
                        Collectors.mapping(row -> new ProvinceStatistics(row.getProvinceCode(),
                                row.getProvinceName(), row.getCustomerCount()), Collectors.toList())));

        List<RegionStatistics> regions = Arrays.stream(RegionEnum.values())
                .map(region -> RegionStatistics.of(region, provincesByRegion.getOrDefault(region, List.of())))
                .toList();

        return CustomerLocationStatisticsResponse.of(regions);
    }
}
