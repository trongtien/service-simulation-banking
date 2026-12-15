package com.site.corebanking.payment.dto.responses;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

/** Lệnh chuyển khoản đã hạch toán: 2 bút toán TRANSFER_OUT / TRANSFER_IN ghi trong cùng 1 transaction. */
public record TransferResponse(
        Long id,

        Long fromAccountId,

        Long toAccountId,

        BigDecimal amount,

        @Schema(description = "Phí bên chuyển trả, đã trừ trên bút toán TRANSFER_OUT")
        BigDecimal fee,

        String location,

        @Schema(description = "Bút toán TRANSFER_OUT trên tài khoản chuyển")
        Long outgoingTransactionId,

        @Schema(description = "Bút toán TRANSFER_IN trên tài khoản nhận")
        Long incomingTransactionId,

        LocalDateTime createdAt) {
}
