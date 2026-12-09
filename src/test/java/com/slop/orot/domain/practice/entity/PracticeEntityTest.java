package com.slop.orot.domain.practice.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PracticeEntityTest {

    @ParameterizedTest
    @CsvSource({"MET, 3, 3", "PARTIAL, 3, 1.5", "NONE, 3, 0"})
    void 항목_점수는_판정_값에_배점을_곱한다(Verdict verdict, int maxScore, String expected) {
        PracticeProblem problem = PracticeProblem.builder().build();

        PracticeScore score = PracticeScore.builder()
                .practiceSubmission(submissionOf(problem))
                .practiceCriteria(criteriaOf(problem, maxScore))
                .verdict(verdict)
                .reason("근거")
                .build();

        assertThat(score.getScore()).isEqualByComparingTo(new BigDecimal(expected));
    }

    @Test
    void 다른_문제의_평가_기준으로는_채점하지_않는다() {
        PracticeSubmission submission = submissionOf(PracticeProblem.builder().build());
        PracticeCriteria otherCriteria = criteriaOf(PracticeProblem.builder().build(), 3);

        assertThatThrownBy(() -> PracticeScore.builder()
                .practiceSubmission(submission)
                .practiceCriteria(otherCriteria)
                .verdict(Verdict.MET)
                .reason("근거")
                .build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 인스턴스가_달라도_같은_id의_문제면_채점한다() {
        // 저장된 엔티티는 같은 문제라도 프록시와 실제 객체처럼 인스턴스가 다를 수 있다
        PracticeProblem problem = PracticeProblem.builder().build();
        PracticeProblem sameIdProblem = PracticeProblem.builder().build();
        ReflectionTestUtils.setField(problem, "practiceProblemId", 1L);
        ReflectionTestUtils.setField(sameIdProblem, "practiceProblemId", 1L);

        PracticeScore score = PracticeScore.builder()
                .practiceSubmission(submissionOf(problem))
                .practiceCriteria(criteriaOf(sameIdProblem, 2))
                .verdict(Verdict.PARTIAL)
                .reason("근거")
                .build();

        assertThat(score.getScore()).isEqualByComparingTo("1");
    }

    private static PracticeSubmission submissionOf(PracticeProblem problem) {
        return PracticeSubmission.builder().practiceProblem(problem).content("답안").build();
    }

    private static PracticeCriteria criteriaOf(PracticeProblem problem, int maxScore) {
        return PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.FIND)
                .item("응답 지연 값을 찾았는가")
                .expectedValue("1200ms")
                .maxScore(maxScore)
                .build();
    }

    @Test
    void 검수_사유가_없으면_공개_상태로_만든다() {
        PracticeProblem problem = PracticeProblem.builder().build();

        assertThat(problem.getStatus()).isEqualTo(PracticeProblemStatus.PUBLISHED);
    }

    @Test
    void 검수_사유가_있으면_확인_필요_상태로_만든다() {
        PracticeProblem problem = PracticeProblem.builder()
                .checkReason("계산 결과 37.5가 자료 값 40과 다르다")
                .build();

        assertThat(problem.getStatus()).isEqualTo(PracticeProblemStatus.NEEDS_CHECK);
    }
}
