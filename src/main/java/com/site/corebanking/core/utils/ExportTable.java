package com.site.corebanking.core.utils;

import java.util.List;

/** 1 bảng dữ liệu để xuất file: 1 sheet trong Excel, 1 bảng trong PDF. */
public record ExportTable(
        String name,
        List<String> headers,
        List<List<Object>> rows) {
}
