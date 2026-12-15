package com.site.corebanking.account.controllers;

import java.security.Principal;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.account.constants.MessageErrorAccount;
import com.site.corebanking.account.dto.requests.ChangeOwnAccountStatusRequest;
import com.site.corebanking.account.dto.responses.AccountResponse;
import com.site.corebanking.account.services.UserAccountService;
import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.ErrorResponse;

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
@RequireRole({ RoleEnum.USER, RoleEnum.ADMIN })
@RequiredArgsConstructor
@Tag(name = "My account", description = "Customer actions on their own accounts")
public class UserAccountController {

    private final UserAccountService userAccountService;

    @Operation(summary = "Lock my account", description = "Locks one of the logged-in customer's accounts. Locking a locked account is a no-op.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = @Content(schema = @Schema(implementation = AccountResponse.class))),
            @ApiResponse(responseCode = "400", description = "Missing or invalid reason", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorAccount.NOT_FOUND_ID, content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = MessageErrorAccount.ACCOUNT_CLOSED, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/{id}/lock")
    public ResponseEntity<AccountResponse> lock(
            @Parameter(description = "Id account", example = "1") @PathVariable Long id,
            @Valid @RequestBody ChangeOwnAccountStatusRequest request,
            Principal principal) {
        return ResponseEntity.ok(userAccountService.lock(id, request.reason(), principal.getName()));
    }

    @Operation(summary = "Unlock my account", description = "Only works when the customer made the last lock. "
            + "An account locked by an admin can only be unlocked by an admin.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = @Content(schema = @Schema(implementation = AccountResponse.class))),
            @ApiResponse(responseCode = "400", description = "Missing or invalid reason", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorAccount.NOT_FOUND_ID, content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = MessageErrorAccount.LOCKED_BY_BANK + " / "
                    + MessageErrorAccount.ACCOUNT_CLOSED, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/{id}/unlock")
    public ResponseEntity<AccountResponse> unlock(
            @Parameter(description = "Id account", example = "1") @PathVariable Long id,
            @Valid @RequestBody ChangeOwnAccountStatusRequest request,
            Principal principal) {
        return ResponseEntity.ok(userAccountService.unlock(id, request.reason(), principal.getName()));
    }
}
