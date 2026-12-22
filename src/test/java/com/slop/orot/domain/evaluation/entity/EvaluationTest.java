package com.slop.orot.domain.evaluation.entity;

import com.slop.orot.domain.evaluation.support.EvaluationRetryPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 12, 0);

    private final EvaluationRetryPolicy policy = new EvaluationRetryPolicy(List.of(2, 2, 1), List.of(20, 60), 2);

    private void failUntilStopped(Evaluation evaluation, int expectedAttempts) {
        for (int i = 1; i <= expectedAttempts; i++) {
            assertThat(evaluation.isPending()).as("%d번째 시도 전", i).isTrue();
            evaluation.recordFailure(policy, NOW);
        }
        assertThat(evaluation.isFailed()).isTrue();
        assertThat(evaluation.getEvaluatedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("2번, 2번, 1번 실패할 때마다 FAILED로 멈추고 누적 횟수를 이어 센다")
    void failInRounds() {
        Evaluation evaluation = Evaluation.builder().build();

        failUntilStopped(evaluation, 2);
        evaluation.requeue();
        failUntilStopped(evaluation, 2);
        evaluation.requeue();
        failUntilStopped(evaluation, 1);

        assertThat(evaluation.getRetryCount()).isEqualTo(5);
        assertThat(evaluation.isRequeued()).isFalse();
    }

    @Test
    @DisplayName("관리자 재시도는 누를 때마다 2번만 시도하고, 자동 재시도 대상에서 빠진다")
    void adminRetry() {
        Evaluation evaluation = Evaluation.builder().build();
        failUntilStopped(evaluation, 2);

        for (int press = 0; press < 2; press++) {
            evaluation.requeueByAdmin();
            failUntilStopped(evaluation, 2);
            assertThat(evaluation.getRetryCount()).isEqualTo(2);
            assertThat(evaluation.isRequeued()).isTrue();
        }
    }
}
