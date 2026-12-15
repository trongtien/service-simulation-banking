package com.site.corebanking.report.controllers;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.report.dto.responses.TotalAccountTransactionByTierResponse;
import com.site.corebanking.report.dto.responses.TotalCustomerByProvinceResponse;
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
}
