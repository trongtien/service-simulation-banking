package com.site.corebanking.report.services;

import com.site.corebanking.report.dto.responses.AccountTierStatisticsResponse;
import com.site.corebanking.report.dto.responses.CustomerLocationStatisticsResponse;

public interface StatisticsService {
    /** Số tài khoản chưa đóng và số giao dịch của chúng theo hạng số dư (AccountTierEnum). */
    AccountTierStatisticsResponse accountsByTier();

    /** Số khách hàng chưa xóa theo vùng miền và tỉnh/thành. */
    CustomerLocationStatisticsResponse customersByLocation();
}
