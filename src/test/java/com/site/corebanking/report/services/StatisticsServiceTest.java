package com.site.corebanking.report.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
import com.site.corebanking.report.services.impl.StatisticsServiceImpl;

@ExtendWith(MockitoExtension.class)
class StatisticsServiceTest {

    private static final BigDecimal MEDIUM_MIN = new BigDecimal("10000000");
    private static final BigDecimal HIGH_MIN = new BigDecimal("100000000");

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private StatisticsServiceImpl statisticsService;

    @Test
    void tier_bounds_are_contiguous() {
        assertThat(AccountTierEnum.LOW.getMinBalance()).isEqualByComparingTo("0");
        assertThat(AccountTierEnum.LOW.getMaxBalance()).isEqualTo(AccountTierEnum.MEDIUM.getMinBalance());
        assertThat(AccountTierEnum.MEDIUM.getMaxBalance()).isEqualTo(AccountTierEnum.HIGH.getMinBalance());
        assertThat(AccountTierEnum.HIGH.getMaxBalance()).isNull();
    }

    @Test
    void accounts_by_tier_lists_every_tier_in_order_and_sums_totals() {
        // DB không trả dòng cho hạng không có tài khoản (ở đây: MEDIUM), thứ tự dòng
        // tùy ý
        when(accountRepository.countByTier(MEDIUM_MIN, HIGH_MIN)).thenReturn(List.of(
                tierRow("HIGH", 2, 30),
                tierRow("LOW", 5, 12)));

        AccountTierStatisticsResponse result = statisticsService.accountsByTier();

        assertThat(result.tiers())
                .extracting(TierStatistics::tier, TierStatistics::accountCount, TierStatistics::transactionCount)
                .containsExactly(
                        tuple(AccountTierEnum.LOW, 5L, 12L),
                        tuple(AccountTierEnum.MEDIUM, 0L, 0L),
                        tuple(AccountTierEnum.HIGH, 2L, 30L));
        assertThat(result.tiers().get(1).minBalance()).isEqualByComparingTo(MEDIUM_MIN);
        assertThat(result.tiers().get(1).maxBalance()).isEqualByComparingTo(HIGH_MIN);
        assertThat(result.totalAccounts()).isEqualTo(7);
        assertThat(result.totalTransactions()).isEqualTo(42);
    }

    @Test
    void accounts_by_tier_without_any_account() {
        when(accountRepository.countByTier(MEDIUM_MIN, HIGH_MIN)).thenReturn(List.of());

        AccountTierStatisticsResponse result = statisticsService.accountsByTier();

        assertThat(result.tiers()).hasSize(AccountTierEnum.values().length)
                .allSatisfy(tier -> {
                    assertThat(tier.accountCount()).isZero();
                    assertThat(tier.transactionCount()).isZero();
                });
        assertThat(result.totalAccounts()).isZero();
        assertThat(result.totalTransactions()).isZero();
    }

    @Test
    void customers_by_location_groups_provinces_by_region_keeping_query_order() {
        when(customerRepository.countByProvince()).thenReturn(List.of(
                provinceRow("79", "TP. Hồ Chí Minh", RegionEnum.SOUTH, 9),
                provinceRow("01", "Hà Nội", RegionEnum.NORTH, 6),
                provinceRow("92", "Cần Thơ", RegionEnum.SOUTH, 3),
                provinceRow("31", "Hải Phòng", RegionEnum.NORTH, 0)));

        CustomerLocationStatisticsResponse result = statisticsService.customersByLocation();

        assertThat(result.totalCustomers()).isEqualTo(18);
        // Đủ 3 vùng theo thứ tự enum, vùng không có dòng nào (CENTRAL) vẫn có mặt với 0
        assertThat(result.regions())
                .extracting(RegionStatistics::region, RegionStatistics::customerCount)
                .containsExactly(
                        tuple(RegionEnum.NORTH, 6L),
                        tuple(RegionEnum.CENTRAL, 0L),
                        tuple(RegionEnum.SOUTH, 12L));
        assertThat(result.regions().get(0).provinces()).containsExactly(
                new ProvinceStatistics("01", "Hà Nội", 6),
                new ProvinceStatistics("31", "Hải Phòng", 0));
        assertThat(result.regions().get(1).provinces()).isEmpty();
        assertThat(result.regions().get(2).provinces())
                .extracting(ProvinceStatistics::code)
                .containsExactly("79", "92");
    }

    private static AccountTierCountView tierRow(String tier, long accountCount, long transactionCount) {
        return new AccountTierCountView() {
            @Override
            public String getTier() {
                return tier;
            }

            @Override
            public long getAccountCount() {
                return accountCount;
            }

            @Override
            public long getTransactionCount() {
                return transactionCount;
            }
        };
    }

    private static ProvinceCustomerCountView provinceRow(String code, String name, RegionEnum region,
            long customerCount) {
        return new ProvinceCustomerCountView() {
            @Override
            public String getProvinceCode() {
                return code;
            }

            @Override
            public String getProvinceName() {
                return name;
            }

            @Override
            public RegionEnum getRegion() {
                return region;
            }

            @Override
            public long getCustomerCount() {
                return customerCount;
            }
        };
    }
}
