package com.slop.orot.domain.statistics.dto;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public enum HistoryPeriod {
    WEEK,
    MONTH;

    // PostgreSQL TIMESTAMP의 마이크로초 정밀도에 맞춰 다음 날 자정으로 반올림되지 않게 한다.
    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59, 999_999_000);

    public LocalDateTime comparisonAt(LocalDateTime now) {
        return this == WEEK ? now.minusWeeks(1) : now.minusMonths(1);
    }

    public List<LocalDateTime> sampleTimes(LocalDateTime now) {
        List<LocalDateTime> times = new ArrayList<>();
        if (this == WEEK) {
            for (int days = 6; days > 0; days--) {
                times.add(now.toLocalDate().minusDays(days).atTime(END_OF_DAY));
            }
        } else {
            for (int months = 5; months > 0; months--) {
                times.add(YearMonth.from(now).minusMonths(months).atEndOfMonth().atTime(END_OF_DAY));
            }
        }
        times.add(now);
        return List.copyOf(times);
    }
}
