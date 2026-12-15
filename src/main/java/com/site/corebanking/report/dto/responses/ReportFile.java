package com.site.corebanking.report.dto.responses;

/** File báo cáo đã xuất, controller trả về dạng tải xuống (Content-Disposition: attachment). */
public record ReportFile(
        String fileName,
        String contentType,
        byte[] content) {
}
