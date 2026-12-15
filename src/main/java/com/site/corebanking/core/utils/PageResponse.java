package com.site.corebanking.core.utils;

import java.util.List;

import org.springframework.data.domain.Page;

import io.swagger.v3.oas.annotations.media.Schema;

public record PageResponse<T>(
        List<T> items,

        @Schema(description = "Trang hiện tại (bắt đầu từ 1)", example = "1")
        int page,

        @Schema(description = "Số bản ghi mỗi trang", example = "20")
        int size,

        @Schema(description = "Tổng số bản ghi khớp bộ lọc", example = "135")
        long totalElements,

        @Schema(description = "Tổng số trang", example = "7")
        int totalPages) {

    /** Page của Spring đánh số trang từ 0, response đánh số từ 1. */
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber() + 1, page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
