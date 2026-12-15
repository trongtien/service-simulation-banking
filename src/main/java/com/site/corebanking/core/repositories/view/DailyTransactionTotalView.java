package com.site.corebanking.core.repositories.view;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.site.corebanking.core.enums.TransactionTypeEnum;

/**
 * 1 dòng kết quả của TransactionRepository.sumByDayAndType: tổng các giao dịch
 * cùng loại trong 1 ngày.
 */
public interface DailyTransactionTotalView {
    LocalDate getTransactionDate();

    TransactionTypeEnum getTransactionType();

    long getTransactionCount();

    BigDecimal getTotalAmount();

    BigDecimal getTotalFee();
}
