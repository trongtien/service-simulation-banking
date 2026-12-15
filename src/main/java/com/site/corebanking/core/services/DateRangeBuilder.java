package com.site.corebanking.core.services;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;

import com.site.corebanking.core.enums.ReportTimeAnnualTypeEnum;

public class DateRangeBuilder {
    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59, 999_999_000);
    private final ReportTimeAnnualTypeEnum reportTimeAnnualstype;
    private LocalDate date = LocalDate.now();

    private DateRangeBuilder(ReportTimeAnnualTypeEnum type) {
        this.reportTimeAnnualstype = type;
    }

    public static DateRangeBuilder ofWithAnualType(ReportTimeAnnualTypeEnum type) {
        return new DateRangeBuilder(type);
    }

    public static DateRange ofWithDateRange(LocalDate fromDate, LocalDate toDate) {
        LocalDateTime from = fromDate.atStartOfDay();
        LocalDateTime to = toDate.atTime(END_OF_DAY);

        return new DateRange(from, to);
    }

    public record DateRange(
            LocalDateTime fromDate,
            LocalDateTime toDate

    ) {
    }

    public DateRange build() {
        LocalDate fromDate;
        LocalDate toDate;
        switch (reportTimeAnnualstype) {
            case DAY -> {
                fromDate = date;
                toDate = date;
            }

            case WEEK -> {
                fromDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                toDate = fromDate.plusDays(6);
            }

            case MONTH -> {
                fromDate = date.withDayOfMonth(1);
                toDate = date.with(TemporalAdjusters.lastDayOfMonth());
            }

            case YEAR -> {
                fromDate = date.withDayOfYear(1);
                toDate = date.with(TemporalAdjusters.lastDayOfYear());
            }

            case QUARTER_1 -> {
                fromDate = LocalDate.of(date.getYear(), 1, 1);
                toDate = LocalDate.of(date.getYear(), 3, 31);
            }

            case QUARTER_2 -> {
                fromDate = LocalDate.of(date.getYear(), 4, 1);
                toDate = LocalDate.of(date.getYear(), 6, 30);
            }

            case QUARTER_3 -> {
                fromDate = LocalDate.of(date.getYear(), 7, 1);
                toDate = LocalDate.of(date.getYear(), 9, 30);
            }

            case QUARTER_4 -> {
                fromDate = LocalDate.of(date.getYear(), 10, 1);
                toDate = LocalDate.of(date.getYear(), 12, 31);
            }
            case LAST_3_MONTHS -> {
                toDate = date;
                fromDate = date.minusMonths(3).plusDays(1);
            }

            default -> throw new IllegalArgumentException(
                    "Unsupported period type");
        }

        return new DateRange(fromDate.atStartOfDay(), toDate.atTime(END_OF_DAY));
    }
}
