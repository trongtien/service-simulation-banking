package com.site.corebanking.payment.services.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.repositories.TransferRepository;
import com.site.corebanking.payment.constants.MessageErrorTransaction;
import com.site.corebanking.payment.dto.requests.TransferRequest;
import com.site.corebanking.payment.dto.responses.TransferResponse;
import com.site.corebanking.payment.mapper.TransferMapper;
import com.site.corebanking.payment.services.AccountLedger;
import com.site.corebanking.payment.services.AccountLedger.AccountPair;
import com.site.corebanking.payment.services.TransferService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TransferServiceImpl implements TransferService {

    private final TransferRepository transferRepository;
    private final AccountLedger ledger;
    private final TransferMapper transferMapper;

    @Override
    @Transactional
    public TransferResponse transfer(TransferRequest request) {
        Long fromId = request.fromAccountId();
        Long toId = request.toAccountId();
        if (fromId.equals(toId)) {
            throw new BusinessException(MessageErrorTransaction.SAME_ACCOUNT_TRANSFER);
        }

        AccountPair accounts = ledger.lockPair(fromId, toId);
        // Kiểm tra cả 2 bên trước khi ghi, để báo lỗi rõ bên nào không ACTIVE
        ledger.requireActive(accounts.source(), MessageErrorTransaction.SOURCE_ACCOUNT_NOT_ACTIVE);
        ledger.requireActive(accounts.destination(), MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_ACTIVE);

        TransactionEntity outgoing = ledger.post(accounts.source(), TransactionTypeEnum.TRANSFER_OUT,
                request.amount(), request.location());
        TransactionEntity incoming = ledger.post(accounts.destination(), TransactionTypeEnum.TRANSFER_IN,
                request.amount(), request.location());

        return transferMapper.toResponse(
                transferRepository.save(transferMapper.toEntity(request, outgoing, incoming)));
    }

    @Override
    @Transactional(readOnly = true)
    public TransferResponse getById(Long transferId) {
        return transferRepository.findById(transferId)
                .map(transferMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorTransaction.TRANSFER_NOT_FOUND));
    }
}
