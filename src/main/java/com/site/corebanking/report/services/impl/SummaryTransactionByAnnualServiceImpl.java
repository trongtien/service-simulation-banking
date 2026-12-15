package com.site.corebanking.report.services.impl;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.core.enums.ReportTimeAnnualTypeEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.repositories.SummaryTransactionByAnnualRepository;
import com.site.corebanking.core.repositories.SummaryTransactionByAnnualRepository.SummaryTransactionByAnnualView;
import com.site.corebanking.core.services.DateRangeBuilder;
import com.site.corebanking.core.services.DateRangeBuilder.DateRange;
import com.site.corebanking.report.constants.MessageErrorReport;
import com.site.corebanking.report.dto.responses.SummaryTransactionByAnnualResponse;
import com.site.corebanking.report.services.SummaryTransactionByAnnualService;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class SummaryTransactionByAnnualServiceImpl implements SummaryTransactionByAnnualService {
    private final SummaryTransactionByAnnualRepository summaryTransactionByAnnualRepository;

    @Override
    @Transactional(readOnly = true)
    public SummaryTransactionByAnnualResponse execute(LocalDate from, LocalDate to,
            ReportTimeAnnualTypeEnum reportTimeAnnualType, List<TransactionTypeEnum> transactionTypes) {

        if ((from == null) != (to == null)) {
            throw new BusinessException(MessageErrorReport.INCOMPLETE_DATE_RANGE);
        }

        DateRange range;
        if (reportTimeAnnualType != null && from == null && to == null) {
            range = DateRangeBuilder.ofWithAnualType(reportTimeAnnualType).build();
        } else if (reportTimeAnnualType == null && from != null && to != null && !from.isAfter(to)) {
            range = DateRangeBuilder.ofWithDateRange(from, to);
        } else {
            range = DateRangeBuilder.ofWithAnualType(ReportTimeAnnualTypeEnum.DAY).build();
        }

        List<String> typeNames = transactionTypes == null ? List.of()
                : transactionTypes.stream().filter(Objects::nonNull).map(Enum::name).toList();

        SummaryTransactionByAnnualView view = summaryTransactionByAnnualRepository.execute(range.fromDate(),
                range.toDate(), typeNames);

        return new SummaryTransactionByAnnualResponse(view.getTransactionCount(), view.getTotalAmount(),
                view.getMaxAmount(), view.getMinAmount(), view.getAverageAmount(), view.getTotalFee());
    }
}
