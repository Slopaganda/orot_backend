package com.slop.orot.domain.practice.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PracticeSubmissionTest {

    @Test
    @DisplayName("채점에 실패한 풀이는 답안을 그대로 둔 채 평가 중으로 되돌릴 수 있다")
    void retryEvaluation_failed_returnsToEvaluating() {
        PracticeSubmission submission = submission();
        submission.failEvaluation();

        submission.retryEvaluation();

        assertThat(submission.getStatus()).isEqualTo(PracticeSubmissionStatus.EVALUATING);
        assertThat(submission.getContent()).isEqualTo("인덱스가 없다.");
    }

    @Test
    @DisplayName("평가 중이거나 채점이 끝난 풀이는 평가 중으로 되돌릴 수 없다")
    void retryEvaluation_notFailed_throws() {
        PracticeSubmission evaluating = submission();
        PracticeSubmission done = submission();
        done.completeEvaluation(70, "해결 방법이 빠졌어요.", LocalDateTime.of(2026, 12, 10, 14, 1));

        assertThatThrownBy(evaluating::retryEvaluation).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(done::retryEvaluation).isInstanceOf(IllegalStateException.class);
        assertThat(done.getStatus()).isEqualTo(PracticeSubmissionStatus.DONE);
        assertThat(done.getTotalScore()).isEqualTo(70);
    }

    private static PracticeSubmission submission() {
        PracticeProblem problem = PracticeProblem.builder().title("느린 주문 조회 API").passScore(60).build();

        return PracticeSubmission.builder().practiceProblem(problem).content("인덱스가 없다.").build();
    }
}
