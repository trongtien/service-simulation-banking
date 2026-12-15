package com.site.corebanking.core.enums;

import java.util.Arrays;
import java.util.List;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TransactionTypeEnum {
    /** Nap */
    DEPOSIT,
    /** Rut */
    WITHDRAW,
    /** Nhan Chuyen khoang */
    TRANSFER_IN,
    /** Chuyen di */
    TRANSFER_OUT,
    /** Phi duy tri tai khoan */
    MAINTENANCE_FEE;

    public boolean isCredit() {
        return this == DEPOSIT || this == TRANSFER_IN;
    }

    public static List<String> getTransactionTypeName() {
        return Arrays.stream(values()).filter(TransactionTypeEnum::isCredit).map(Enum::name).toList();
    }
}
