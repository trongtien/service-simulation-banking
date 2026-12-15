package com.site.corebanking.payment.services;

import com.site.corebanking.payment.dto.requests.TransferRequest;
import com.site.corebanking.payment.dto.responses.TransferResponse;

public interface TransferService {

    TransferResponse transfer(TransferRequest request, String ownerCusNo);

    TransferResponse getById(Long transferId, String ownerCusNo);
}
