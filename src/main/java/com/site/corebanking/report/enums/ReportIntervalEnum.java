package com.site.corebanking.report.enums;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjuster;
import java.time.temporal.TemporalAdjusters;

import lombok.RequiredArgsConstructor;

/** Độ dài mỗi điểm của xu hướng giao dịch trong báo cáo. */
@RequiredArgsConstructor
public enum ReportIntervalEnum {
    DAY(ChronoUnit.DAYS, date -> date),
    /** Tuần theo ISO: thứ Hai - Chủ nhật */
    WEEK(ChronoUnit.WEEKS, TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    /** Tháng dương lịch */
    MONTH(ChronoUnit.MONTHS, TemporalAdjusters.firstDayOfMonth());

    private final ChronoUnit unit;
    private final TemporalAdjuster toStart;

    /** Ngày đầu của chu kỳ chứa {@code date}. */
    public LocalDate startOf(LocalDate date) {
        return date.with(toStart);
    }

    /** Ngày đầu của chu kỳ kế tiếp, với {@code start} là ngày đầu một chu kỳ. */
    public LocalDate next(LocalDate start) {
        return start.plus(1, unit);
    }
}
