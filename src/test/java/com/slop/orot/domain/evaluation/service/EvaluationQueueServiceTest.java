package com.slop.orot.domain.evaluation.service;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.evaluation.support.EvaluationRetryPolicy;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class EvaluationQueueServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 12, 0);

    @Test
    @DisplayName("2~3번 실패는 20분 전, 4번 실패는 60분 전에 멈춘 평가를 다시 대기시킨다")
    void requeueFailed() {
        EvaluationRepository evaluationRepository = mock(EvaluationRepository.class);
        EvaluationRetryPolicy policy = new EvaluationRetryPolicy(List.of(2, 2, 1), List.of(20, 60), 2);
        Evaluation second = failed(policy, 2);
        Evaluation third = failed(policy, 2);
        third.requeue();
        third.recordFailure(policy, NOW);
        third.recordFailure(policy, NOW);
        given(evaluationRepository.findRequeueableForUpdate(eq(2), eq(4), eq(NOW.minusMinutes(20)), any()))
                .willReturn(List.of(second));
        given(evaluationRepository.findRequeueableForUpdate(eq(4), eq(5), eq(NOW.minusMinutes(60)), any()))
                .willReturn(List.of(third));

        int requeued = new EvaluationQueueService(mock(SubmissionRepository.class), evaluationRepository, policy)
                .requeueFailed(NOW);

        assertThat(requeued).isEqualTo(2);
        assertThat(second.isPending()).isTrue();
        assertThat(third.isPending()).isTrue();
        assertThat(third.getRetryCount()).isEqualTo(4);
    }

    private static Evaluation failed(EvaluationRetryPolicy policy, int times) {
        Evaluation evaluation = Evaluation.builder().build();
        for (int i = 0; i < times; i++) {
            evaluation.recordFailure(policy, NOW);
        }
        return evaluation;
    }
}
