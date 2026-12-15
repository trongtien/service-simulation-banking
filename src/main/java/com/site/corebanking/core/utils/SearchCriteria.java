package com.site.corebanking.core.utils;

import com.site.corebanking.core.enums.SearchOperationEnum;

/**
 * Một điều kiện WHERE: {@code key} là tên field của entity, hỗ trợ field lồng
 * qua dấu chấm
 * (vd: "province.region").
 */
public record SearchCriteria(String key, SearchOperationEnum operation, Object value) {
}
