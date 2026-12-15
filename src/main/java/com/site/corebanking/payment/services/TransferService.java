package com.site.corebanking.payment.services;

import com.site.corebanking.payment.dto.requests.TransferRequest;
import com.site.corebanking.payment.dto.responses.TransferResponse;

/** Chuyển khoản đồng bộ: kiểm tra và ghi 2 bút toán trong cùng 1 transaction, trả về lệnh đã hạch toán. */
public interface TransferService {
    TransferResponse transfer(TransferRequest request);

    TransferResponse getById(Long transferId);
}
