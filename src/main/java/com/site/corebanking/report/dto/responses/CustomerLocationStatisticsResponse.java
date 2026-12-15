package com.site.corebanking.report.dto.responses;

import java.util.List;

import com.site.corebanking.core.enums.RegionEnum;

import io.swagger.v3.oas.annotations.media.Schema;

/** Phân bố khách hàng chưa xóa theo vùng miền, trong mỗi vùng chia tiếp theo tỉnh/thành. */
public record CustomerLocationStatisticsResponse(
        @Schema(description = "Tổng số khách hàng chưa xóa", example = "250")
        long totalCustomers,
        @Schema(description = "Đủ 3 vùng theo thứ tự NORTH, CENTRAL, SOUTH")
        List<RegionStatistics> regions) {

    public static CustomerLocationStatisticsResponse of(List<RegionStatistics> regions) {
        return new CustomerLocationStatisticsResponse(
                regions.stream().mapToLong(RegionStatistics::customerCount).sum(), regions);
    }

    public record RegionStatistics(
            @Schema(example = "SOUTH")
            RegionEnum region,
            @Schema(description = "Số khách hàng trong vùng", example = "120")
            long customerCount,
            @Schema(description = "Mọi tỉnh/thành của vùng (kể cả tỉnh chưa có khách hàng), đông nhất trước")
            List<ProvinceStatistics> provinces) {

        public static RegionStatistics of(RegionEnum region, List<ProvinceStatistics> provinces) {
            return new RegionStatistics(region,
                    provinces.stream().mapToLong(ProvinceStatistics::customerCount).sum(), provinces);
        }
    }

    public record ProvinceStatistics(
            @Schema(example = "79")
            String code,
            @Schema(example = "TP. Hồ Chí Minh")
            String name,
            @Schema(example = "95")
            long customerCount) {
    }
}
