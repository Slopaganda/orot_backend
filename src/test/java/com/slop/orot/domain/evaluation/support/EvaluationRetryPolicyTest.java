package com.slop.orot.domain.evaluation.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvaluationRetryPolicyTest {

    @Test
    @DisplayName("누적 2~3번 실패는 20분, 4번 실패는 60분 기다리고 5번이면 더 기다리지 않는다")
    void waits() {
        EvaluationRetryPolicy policy = new EvaluationRetryPolicy(List.of(2, 2, 1), List.of(20, 60), 2);

        assertThat(policy.waits()).containsExactly(
                new EvaluationRetryPolicy.Wait(2, 4, Duration.ofMinutes(20)),
                new EvaluationRetryPolicy.Wait(4, 5, Duration.ofMinutes(60)));
        assertThat(policy.isExhausted(3, false)).isFalse();
        assertThat(policy.isExhausted(6, false)).isTrue();
    }

    @Test
    @DisplayName("묶음 수와 대기 시간 수가 맞지 않거나 0이 있으면 서버를 띄우지 않는다")
    void invalidConfig() {
        assertThatThrownBy(() -> new EvaluationRetryPolicy(List.of(2, 2), List.of(20, 60), 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluationRetryPolicy(List.of(2, 0), List.of(20), 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluationRetryPolicy(List.of(2), List.of(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
