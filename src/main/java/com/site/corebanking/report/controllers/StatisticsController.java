package com.site.corebanking.report.controllers;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.ReportTimeAnnualTypeEnum;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.report.dto.responses.SummaryTransactionByAnnualResponse;
import com.site.corebanking.report.dto.responses.TotalAccountTransactionByTierResponse;
import com.site.corebanking.report.dto.responses.TotalCustomerByProvinceResponse;
import com.site.corebanking.report.services.SummaryTransactionByAnnualService;
import com.site.corebanking.report.services.TotalAccountTransactionByTierService;
import com.site.corebanking.report.services.TotalCustomerByProvinceService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/statistics")
@RequireRole(RoleEnum.ADMIN)
@RequiredArgsConstructor
@Tag(name = "Statistics", description = "Basic statistics on accounts, transactions and customers")
public class StatisticsController {

    private final TotalAccountTransactionByTierService totalAccountTransactionByTierService;
    private final TotalCustomerByProvinceService totalCustomerByProvinceService;
    private final SummaryTransactionByAnnualService summaryTransactionByAnnualService;

    @Operation(summary = "Total accounts and transactions by tier")
    @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS)
    @GetMapping("/total-account-transaction-by-tier")
    public ResponseEntity<List<TotalAccountTransactionByTierResponse>> totalAccountTransactionByTier() {
        return ResponseEntity.ok(totalAccountTransactionByTierService.execute());
    }

    @Operation(summary = "Total customers by province")
    @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS)
    @GetMapping("/total-customer-by-province")
    public ResponseEntity<List<TotalCustomerByProvinceResponse>> totalCustomerByProvince() {
        return ResponseEntity.ok(totalCustomerByProvinceService.execute());
    }

    @Operation(summary = "Transaction summary of a annual")
    @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS)
    @GetMapping("/summary-transaction-by-annual")
    public ResponseEntity<SummaryTransactionByAnnualResponse> summaryTransactionByAnnual(
            @RequestParam(required = false) ReportTimeAnnualTypeEnum type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) List<TransactionTypeEnum> transactionTypes) {

        SummaryTransactionByAnnualResponse result = summaryTransactionByAnnualService.execute(fromDate, toDate, type,
                transactionTypes);

        return ResponseEntity.ok(result);
    }
}
