package com.slop.orot.domain.statistics.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class HistoryPeriodTest {

    @Test
    void 월말과_윤년의_비교시각이_유효하며_마지막_시점은_현재다() {
        LocalDateTime now = LocalDateTime.of(2024, 3, 31, 12, 0);
        assertThat(HistoryPeriod.MONTH.comparisonAt(now)).isEqualTo(LocalDateTime.of(2024, 2, 29, 12, 0));
        assertThat(HistoryPeriod.MONTH.sampleTimes(now)).hasSize(6).isSorted().last().isEqualTo(now);
        assertThat(HistoryPeriod.WEEK.sampleTimes(now)).hasSize(7).isSorted().last().isEqualTo(now);
    }

    @Test
    void 과거_일월_마지막_시각이_DB_정밀도로_다음날이_되지_않는다() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 23, 12, 0);
        for (HistoryPeriod period : HistoryPeriod.values()) {
            var times = period.sampleTimes(now);
            assertThat(times.subList(0, times.size() - 1)).allSatisfy(at -> {
                assertThat(at.getHour()).isEqualTo(23);
                assertThat(at.getMinute()).isEqualTo(59);
                assertThat(at.getSecond()).isEqualTo(59);
                assertThat(at.getNano()).isEqualTo(999_999_000);
            });
        }
    }
}
