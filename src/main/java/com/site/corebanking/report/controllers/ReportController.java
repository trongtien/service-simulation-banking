package com.site.corebanking.report.controllers;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.report.enums.ReportFormatEnum;
import com.site.corebanking.report.services.ExportFinancialReportService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/reports")
@RequireRole(RoleEnum.ADMIN)
@RequiredArgsConstructor
@Tag(name = "Report", description = "Financial report of a period as an Excel file")
public class ReportController {

    private final ExportFinancialReportService exportFinancialReportService;

    @Operation(summary = "Export financial report to Excel")
    @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS)
    @GetMapping("/financial/export")
    public ResponseEntity<byte[]> exportFinancial(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        byte[] file = exportFinancialReportService.exportExcel(fromDate, toDate);
        String fileName = "financial-report_%s_%s.xlsx".formatted(fromDate, toDate);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(ReportFormatEnum.EXCEL.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .body(file);
    }
}
