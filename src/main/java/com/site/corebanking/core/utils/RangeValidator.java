package com.site.corebanking.core.utils;

import com.site.corebanking.core.exception.BusinessException;

public final class RangeValidator {

    private RangeValidator() {
    }

    /**
     * Bộ lọc khoảng (từ - đến): bỏ trống 1 đầu thì hợp lệ, có cả 2 đầu thì from
     * phải <= to.
     */
    public static <C extends Comparable<? super C>> void requireOrdered(C from, C to, String message) {
        if (from != null && to != null && from.compareTo(to) > 0) {
            throw new BusinessException(message);
        }
    }
}
