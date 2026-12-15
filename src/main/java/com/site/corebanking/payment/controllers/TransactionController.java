package com.site.corebanking.payment.controllers;

import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.exception.ErrorResponse;
import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;
import com.site.corebanking.payment.constants.MessageErrorTransaction;
import com.site.corebanking.payment.dto.query.TransactionSearchQuery;
import com.site.corebanking.payment.dto.requests.CashTransactionRequest;
import com.site.corebanking.payment.dto.requests.TransferRequest;
import com.site.corebanking.payment.dto.responses.TransactionResponse;
import com.site.corebanking.payment.dto.responses.TransferResponse;
import com.site.corebanking.payment.services.TransactionService;
import com.site.corebanking.payment.services.TransferService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Giao dịch là sổ cái bất biến: không có API sửa / xóa (PUT, DELETE trả 405).
 * Sai sót được xử lý bằng một giao dịch bù trừ mới, lịch sử luôn khớp với số
 * dư.
 */
@RestController
@RequestMapping("/transactions")
@RequireRole(RoleEnum.ADMIN)
@RequiredArgsConstructor
@Tag(name = "Transaction", description = "Deposit, withdraw, transfer and transaction history")
public class TransactionController {

    private static final String DEBIT_RULES = "Requires an ACTIVE account, amount <= transaction limit and "
            + "balance >= amount + fee.";

    private final TransactionService transactionService;
    private final TransferService transferService;

    @Operation(summary = "Deposit", description = "Adds money to an ACTIVE account. No fee.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = MessageResponseCommon.RESPONSE_CREATED_SUCCESS, content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorTransaction.ACCOUNT_NOT_FOUND, content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = MessageErrorTransaction.ACCOUNT_NOT_ACTIVE, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/deposit")
    public ResponseEntity<TransactionResponse> deposit(@Valid @RequestBody CashTransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.deposit(request));
    }

    @Operation(summary = "Withdraw", description = DEBIT_RULES + " Fee: 0.1% of amount.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = MessageResponseCommon.RESPONSE_CREATED_SUCCESS, content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorTransaction.ACCOUNT_NOT_FOUND, content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = MessageErrorTransaction.INSUFFICIENT_BALANCE + " / "
                    + MessageErrorTransaction.EXCEEDS_TRANSACTION_LIMIT + " / "
                    + MessageErrorTransaction.ACCOUNT_NOT_ACTIVE, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(@Valid @RequestBody CashTransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.withdraw(request));
    }

    @Operation(summary = "Transfer", description = "Posts TRANSFER_OUT (amount + fee) on the source and TRANSFER_IN "
            + "on the destination in one DB transaction: both legs are saved or neither is. "
            + DEBIT_RULES + " Destination must exist and be ACTIVE. Fee (paid by sender): 0.05% of amount.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = MessageResponseCommon.RESPONSE_CREATED_SUCCESS, content = @Content(schema = @Schema(implementation = TransferResponse.class))),
            @ApiResponse(responseCode = "400", description = MessageErrorTransaction.SAME_ACCOUNT_TRANSFER, content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorTransaction.SOURCE_ACCOUNT_NOT_FOUND + " / "
                    + MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_FOUND, content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = MessageErrorTransaction.INSUFFICIENT_BALANCE + " / "
                    + MessageErrorTransaction.EXCEEDS_TRANSACTION_LIMIT + " / "
                    + MessageErrorTransaction.SOURCE_ACCOUNT_NOT_ACTIVE + " / "
                    + MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_ACTIVE, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/transfer")
    public ResponseEntity<TransferResponse> transfer(@Valid @RequestBody TransferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transferService.transfer(request));
    }

    @Operation(summary = "Get transfer by ID", description = "A completed transfer with the ids of its two "
            + "transactions (TRANSFER_OUT, TRANSFER_IN).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = @Content(schema = @Schema(implementation = TransferResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorTransaction.TRANSFER_NOT_FOUND, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/transfer/{id}")
    public ResponseEntity<TransferResponse> getTransfer(
            @Parameter(description = "Id transfer", example = "1") @PathVariable Long id) {
        return ResponseEntity.ok(transferService.getById(id));
    }

    @Operation(summary = "Get transaction by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS, content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "404", description = MessageErrorTransaction.NOT_FOUND_ID, content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getById(
            @Parameter(description = "Id transaction", example = "1") @PathVariable Long id) {
        return ResponseEntity.ok(transactionService.getById(id));
    }

    @Operation(summary = "List / search transactions", description = "Paged by page (from 1) and size, newest first. "
            + "All filters are optional and combined with AND.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = MessageResponseCommon.RESPONSE_SUCCESS),
            @ApiResponse(responseCode = "400", description = "Invalid filter value", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<PageResponse<TransactionResponse>> getAll(
            @ParameterObject @Valid @ModelAttribute TransactionSearchQuery query,
            @ParameterObject @Valid @ModelAttribute CommonPaginationQuery pagination) {
        return ResponseEntity.ok(transactionService.getAll(query, pagination));
    }
}
