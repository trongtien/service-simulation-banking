package com.site.corebanking.report.constants;

public interface MessageErrorReport {
    String INVALID_DATE_RANGE = "fromDate must be before or equal to toDate";
    String INCOMPLETE_DATE_RANGE = "fromDate and toDate must be provided together";
}
