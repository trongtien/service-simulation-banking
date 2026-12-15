package com.site.corebanking.report.controllers;

import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.ErrorResponse;
import com.site.corebanking.report.constants.MessageErrorReport;
import com.site.corebanking.report.dto.query.FinancialReportQuery;
import com.site.corebanking.report.dto.responses.FinancialReportResponse;
import com.site.corebanking.report.dto.responses.ReportFile;
import com.site.corebanking.report.enums.ReportFormatEnum;
import com.site.corebanking.report.services.FinancialReportService;
import com.site.corebanking.report.services.ReportExportService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/reports")
@RequireRole(RoleEnum.ADMIN)
@RequiredArgsConstructor
@Tag(name = "Report", description = "Financial report of a period, as JSON or as an Excel / PDF file")
public class ReportController {

    private static final String REPORT_CONTENT = "Balances: opening / closing balance of all accounts and the closing "
            + "balance by account tier. Transactions: count, amount and fees collected per transaction type. "
            + "Trend: count, inflow, outflow, fees and net flow per day / week / month (groupBy). "
            + "Period: fromDate to toDate, both days included, at most "
            + FinancialReportQuery.MAX_PERIOD_DAYS + " days.";

    private final FinancialReportService financialReportService;
    private final ReportExportService reportExportService;

    @Operation(summary = "Financial report", description = REPORT_CONTENT)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS),
            @ApiResponse(responseCode = "400", description = MessageErrorReport.INVALID_DATE_RANGE + " / "
                    + MessageErrorReport.PERIOD_TOO_LONG, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/financial")
    public ResponseEntity<FinancialReportResponse> financial(
            @ParameterObject @Valid @ModelAttribute FinancialReportQuery request) {
        return ResponseEntity.ok(financialReportService.generate(request));
    }

    @Operation(summary = "Export financial report", description = "Downloads the financial report as an Excel "
            + "(.xlsx) or PDF file. " + REPORT_CONTENT)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = {
                    @Content(mediaType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
                    @Content(mediaType = MediaType.APPLICATION_PDF_VALUE)
            }),
            @ApiResponse(responseCode = "400", description = MessageErrorReport.INVALID_DATE_RANGE + " / "
                    + MessageErrorReport.PERIOD_TOO_LONG, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/financial/export")
    public ResponseEntity<byte[]> exportFinancial(
            @ParameterObject @Valid @ModelAttribute FinancialReportQuery request,
            @Parameter(description = "File format", example = "EXCEL") @RequestParam ReportFormatEnum format) {
        ReportFile file = reportExportService.exportFinancialReport(request, format);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .body(file.content());
    }
}
