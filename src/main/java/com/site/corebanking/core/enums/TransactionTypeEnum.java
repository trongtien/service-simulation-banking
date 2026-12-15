package com.site.corebanking.core.enums;

import java.util.Arrays;
import java.util.List;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TransactionTypeEnum {
    /** Nap */
    DEPOSIT(true),
    /** Rut */
    WITHDRAW(false),
    /** Nhan Chuyen khoang */
    TRANSFER_IN(true),
    /** Chuyen di */
    TRANSFER_OUT(false),
    /** Phi duy tri tai khoan */
    MAINTENANCE_FEE(false);

    /** true: tiền vào tài khoản (cộng số dư); false: tiền ra (trừ số dư). Phí luôn trừ vào số dư. */
    private final boolean credit;

    /** Tên các loại tiền vào, để truyền vào native query (cột transaction_type lưu tên enum). */
    public static List<String> creditTypeNames() {
        return Arrays.stream(values()).filter(TransactionTypeEnum::isCredit).map(Enum::name).toList();
    }
}
