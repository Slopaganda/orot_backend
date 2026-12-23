package com.slop.orot.domain.statistics.support;

import com.slop.orot.domain.statistics.entity.GrowthSummary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class GrowthSummaryPolicyTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 12, 0);

    @ParameterizedTest
    @CsvSource({"0,3,false", "2,1,false", "3,0,true", "10,0,true"})
    void 첫_분석에는_정상_평가가_세_번_필요하다(int count, int remaining, boolean ready) {
        var status = GrowthSummaryPolicy.status(null, count, NOW);
        assertThat(status.remainingEvaluations()).isEqualTo(remaining);
        assertThat(status.canGenerate()).isEqualTo(ready);
        assertThat(status.requiredEvaluatedCount()).isEqualTo(3);
        assertThat(status.summary()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"3,5,false", "7,1,false", "8,0,true", "9,0,true"})
    void 재분석에는_마지막_분석보다_평가가_다섯_번_늘어야_한다(int count, int remaining, boolean ready) {
        var saved = saved(NOW.minusDays(1));
        var status = GrowthSummaryPolicy.status(saved, count, NOW);
        assertThat(status.remainingEvaluations()).isEqualTo(remaining);
        assertThat(status.canGenerate()).isEqualTo(ready);
        assertThat(status.summary()).isEqualTo("기존 요약");
    }

    @Test
    void 평가가_늘어도_같은_날에는_다시_분석하지_않는다() {
        var status = GrowthSummaryPolicy.status(saved(NOW.minusHours(1)), 8, NOW);
        assertThat(status.canGenerate()).isFalse();
        assertThat(status.unavailableReason()).isEqualTo("DAILY_LIMIT");
        assertThat(status.nextAvailableAt()).isEqualTo(NOW.toLocalDate().plusDays(1).atStartOfDay());
    }

    @Test
    void 한국_시간_자정부터_다음_분석을_허용한다() {
        var midnight = NOW.toLocalDate().atStartOfDay();
        assertThat(GrowthSummaryPolicy.status(saved(midnight.minusNanos(1000)), 8, midnight).canGenerate()).isTrue();
    }

    private GrowthSummary saved(LocalDateTime at) {
        return GrowthSummary.builder().summary("기존 요약").evaluatedCount(3).now(at).build();
    }
}
