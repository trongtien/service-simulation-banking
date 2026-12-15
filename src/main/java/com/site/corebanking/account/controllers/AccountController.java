package com.site.corebanking.account.controllers;

import java.security.Principal;

import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.account.constants.MessageErrorAccount;
import com.site.corebanking.account.constants.MessageErrorCustomer;
import com.site.corebanking.account.dto.query.AccountSearchQuery;
import com.site.corebanking.account.dto.query.CloseAccountQuery;
import com.site.corebanking.account.dto.requests.CreateAccountRequest;
import com.site.corebanking.account.dto.requests.UpdateAccountRequest;
import com.site.corebanking.account.dto.responses.AccountResponse;
import com.site.corebanking.account.dto.responses.AccountStatusHistoryResponse;
import com.site.corebanking.account.services.AccountService;
import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.ErrorResponse;
import com.site.corebanking.core.services.DataScopeService;
import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/accounts")
@RequireRole(RoleEnum.ADMIN)
@RequiredArgsConstructor
@Tag(name = "Account", description = "Bank account management")
public class AccountController {

    private final AccountService accountService;
    private final DataScopeService dataScopeService;

    @Operation(summary = "Open new account", description = "Opens an ACTIVE account with zero balance for an existing customer. "
            + "Add money with POST /transactions/deposit.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = MessageResponseCommon.RESPONSE_CREATED_SUCCESS, content = @Content(schema = @Schema(implementation = AccountResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorCustomer.NOT_FOUND_CUS_NO, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<AccountResponse> create(@Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.create(request));
    }

    @Operation(summary = "Get account by ID", description = "USER can only read their own accounts.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = @Content(schema = @Schema(implementation = AccountResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorAccount.NOT_FOUND_ID, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @RequireRole({ RoleEnum.ADMIN, RoleEnum.USER })
    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getById(
            @Parameter(description = "Id account", example = "1") @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(accountService.getById(id, dataScopeService.ownerCusNo(authentication)));
    }

    @Operation(summary = "Update account", description = "Update transaction limit and status. ACTIVE <-> LOCKED is free; "
            + "CLOSED requires zero balance and is final. statusReason is required when the status changes, "
            + "and the change is recorded in the status history.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = @Content(schema = @Schema(implementation = AccountResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorAccount.NOT_FOUND_ID, content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = MessageErrorAccount.ACCOUNT_CLOSED + " / "
                    + MessageErrorAccount.CLOSE_NON_ZERO_BALANCE, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/{id}")
    public ResponseEntity<AccountResponse> update(
            @Parameter(description = "Id account", example = "1") @PathVariable Long id,
            @Valid @RequestBody UpdateAccountRequest request,
            Principal principal) {
        return ResponseEntity.ok(accountService.update(id, request, principal.getName()));
    }

    @Operation(summary = "Close account", description = "Soft delete: sets status to CLOSED (balance must be zero). "
            + "The account and its transaction history are kept. Closing an already closed account is a no-op.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Closed"),
            @ApiResponse(responseCode = "400", description = "Missing or invalid reason", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorAccount.NOT_FOUND_ID, content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = MessageErrorAccount.CLOSE_NON_ZERO_BALANCE, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> close(
            @Parameter(description = "Id account", example = "1") @PathVariable Long id,
            @ParameterObject @Valid @ModelAttribute CloseAccountQuery query,
            Principal principal) {
        accountService.close(id, query.reason(), principal.getName());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List / search accounts", description = "Paged by page (from 1) and size, newest first (id DESC). "
            + "All filters are optional and combined with AND.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS),
            @ApiResponse(responseCode = "400", description = "Invalid filter value", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @RequireRole({ RoleEnum.ADMIN })
    @GetMapping
    public ResponseEntity<PageResponse<AccountResponse>> getAll(
            @ParameterObject @Valid @ModelAttribute AccountSearchQuery query,
            @ParameterObject @Valid @ModelAttribute CommonPaginationQuery pagination,
            Authentication authentication) {
        return ResponseEntity.ok(accountService.getAll(query, pagination,
                dataScopeService.ownerCusNo(authentication)));
    }

    @Operation(summary = "Get account status history", description = "Every status change of the account with its reason and the admin "
            + "who made it. Paged by page (from 1) and size, newest first (id DESC).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS),
            @ApiResponse(responseCode = "404", description = MessageErrorAccount.NOT_FOUND_ID, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}/status-history")
    public ResponseEntity<PageResponse<AccountStatusHistoryResponse>> getStatusHistory(
            @Parameter(description = "Id account", example = "1") @PathVariable Long id,
            @ParameterObject @Valid @ModelAttribute CommonPaginationQuery pagination) {
        return ResponseEntity.ok(accountService.getStatusHistory(id, pagination));
    }
}
