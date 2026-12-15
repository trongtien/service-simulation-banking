package com.site.corebanking.core.utils;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import io.swagger.v3.oas.annotations.media.Schema;

/** Tham số phân trang dùng chung cho các API danh sách: page bắt đầu từ 1. */
public record CommonPaginationQuery(
        @Schema(description = "Page number, starts from 1", example = "1")
        @Min(value = 1, message = "Page must be at least 1")
        @Max(value = MAX_PAGE, message = "Page must be at most " + MAX_PAGE)
        Integer page,

        @Schema(description = "Page size, default " + DEFAULT_SIZE, example = "20")
        @Min(value = 1, message = "Size must be at least 1")
        @Max(value = MAX_SIZE, message = "Size must be at most " + MAX_SIZE)
        Integer size

) {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_PAGE = 1_000;
    public static final int MAX_SIZE = 100;

    // id là duy nhất nên thứ tự cố định giữa các trang: không lặp, không sót bản ghi
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "id");

    public int pageOrDefault() {
        return page == null ? DEFAULT_PAGE : page;
    }

    public int sizeOrDefault() {
        return size == null ? DEFAULT_SIZE : size;
    }

    /** OFFSET (page - 1) * size LIMIT size, mới nhất trước. */
    public Pageable toPageable() {
        return PageRequest.of(pageOrDefault() - 1, sizeOrDefault(), NEWEST_FIRST);
    }
}
