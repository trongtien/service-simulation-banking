package com.site.corebanking.report.constants;

import com.site.corebanking.report.dto.query.FinancialReportQuery;

public interface MessageErrorReport {
    String INVALID_DATE_RANGE = "fromDate must be before or equal to toDate";
    String INCOMPLETE_DATE_RANGE = "fromDate and toDate must be provided together";
    String PERIOD_TOO_LONG = "Report period must not exceed " + FinancialReportQuery.MAX_PERIOD_DAYS + " days";
}
