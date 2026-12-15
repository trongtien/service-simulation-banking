package com.site.corebanking.payment.mapper;

import org.springframework.stereotype.Component;

import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.entities.TransferEntity;
import com.site.corebanking.payment.dto.requests.TransferRequest;
import com.site.corebanking.payment.dto.responses.TransferResponse;

@Component
public class TransferMapper {
    /** Phí của lệnh chuyển là phí bên chuyển trả, đã ghi trên bút toán TRANSFER_OUT. */
    public TransferEntity toEntity(TransferRequest request, TransactionEntity outgoing, TransactionEntity incoming) {
        TransferEntity transfer = new TransferEntity();
        transfer.setFromAccountId(request.fromAccountId());
        transfer.setToAccountId(request.toAccountId());
        transfer.setAmount(request.amount());
        transfer.setFee(outgoing.getFee());
        transfer.setLocation(request.location().trim());
        transfer.setOutgoingTransactionId(outgoing.getId());
        transfer.setIncomingTransactionId(incoming.getId());
        return transfer;
    }

    public TransferResponse toResponse(TransferEntity transfer) {
        return new TransferResponse(
                transfer.getId(),
                transfer.getFromAccountId(),
                transfer.getToAccountId(),
                transfer.getAmount(),
                transfer.getFee(),
                transfer.getLocation(),
                transfer.getOutgoingTransactionId(),
                transfer.getIncomingTransactionId(),
                transfer.getCreatedAt());
    }
}
