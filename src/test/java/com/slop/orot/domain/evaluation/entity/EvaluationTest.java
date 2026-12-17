package com.slop.orot.domain.evaluation.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 12, 0);

    private static Evaluation failTimes(Evaluation evaluation, int times, int maxRetries) {
        for (int i = 0; i < times; i++) {
            evaluation.recordFailure(maxRetries, NOW);
        }
        return evaluation;
    }

    @Test
    @DisplayName("한도만큼 실패하면 FAILED, 재시도는 한 번만 하고 두 번째 한도에서 다시 FAILED")
    void failThenRequeueOnce() {
        Evaluation evaluation = failTimes(Evaluation.builder().build(), 3, 3);
        assertThat(evaluation.getStatus()).isEqualTo(EvaluationStatus.FAILED);
        assertThat(evaluation.canRequeue()).isTrue();

        evaluation.requeue();
        assertThat(evaluation.isPending()).isTrue();
        failTimes(evaluation, 3, 3);
        assertThat(evaluation.getStatus()).isEqualTo(EvaluationStatus.FAILED);
        assertThat(evaluation.canRequeue()).isFalse();
    }

    @Test
    @DisplayName("재기동 사이에 재시도 횟수 설정이 바뀌어도 재시도 대상과 FAILED 판정이 유지된다")
    void configChange() {
        Evaluation raised = failTimes(Evaluation.builder().build(), 3, 3);
        assertThat(raised.canRequeue()).isTrue();

        Evaluation lowered = failTimes(Evaluation.builder().build(), 2, 3);
        assertThat(lowered.isPending()).isTrue();
        lowered.recordFailure(2, NOW);
        assertThat(lowered.getStatus()).isEqualTo(EvaluationStatus.FAILED);
        assertThat(lowered.canRequeue()).isTrue();
    }
}
