package com.site.corebanking.report.controllers;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.report.dto.responses.AccountTierStatisticsResponse;
import com.site.corebanking.report.dto.responses.CustomerLocationStatisticsResponse;
import com.site.corebanking.report.services.StatisticsService;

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

    private final StatisticsService statisticsService;

    @Operation(summary = "Accounts and transactions by account tier", description = "Open accounts (ACTIVE, LOCKED) "
            + "grouped by current balance: LOW < 10,000,000 VND <= MEDIUM < 100,000,000 VND <= HIGH, with the number "
            + "of transactions of the accounts in each tier. CLOSED accounts are left out: their balance is always "
            + "zero, so they would only inflate the LOW tier. Every tier is listed, with 0 when it has no account.")
    @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS)
    @GetMapping("/accounts/by-tier")
    public ResponseEntity<AccountTierStatisticsResponse> accountsByTier() {
        return ResponseEntity.ok(statisticsService.accountsByTier());
    }

    @Operation(summary = "Customers by location", description = "Number of customers (soft-deleted ones excluded) "
            + "per region, and per province inside each region. All 3 regions and all 34 provinces are listed, "
            + "provinces with the most customers first.")
    @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS)
    @GetMapping("/customers/by-location")
    public ResponseEntity<CustomerLocationStatisticsResponse> customersByLocation() {
        return ResponseEntity.ok(statisticsService.customersByLocation());
    }
}
