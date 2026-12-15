package com.site.corebanking.report.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Định dạng file xuất báo cáo. */
@Getter
@RequiredArgsConstructor
public enum ReportFormatEnum {
    EXCEL("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    PDF("pdf", "application/pdf");

    private final String extension;
    private final String contentType;
}
