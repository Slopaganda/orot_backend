package com.slop.orot.domain.practice.entity;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PracticeScoreTest {

    @Test
    void 같은_문제의_평가_기준이면_채점_결과를_만든다() {
        PracticeProblem problem = PracticeProblem.builder().build();

        PracticeScore score = scoreOf(submissionOf(problem), criteriaOf(problem));

        assertThat(score.getScore()).isEqualTo(40);
    }

    @Test
    void 다른_문제의_평가_기준으로는_채점하지_않는다() {
        PracticeSubmission submission = submissionOf(PracticeProblem.builder().build());
        PracticeCriteria otherCriteria = criteriaOf(PracticeProblem.builder().build());

        assertThatThrownBy(() -> scoreOf(submission, otherCriteria))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 인스턴스가_달라도_같은_id의_문제면_채점한다() {
        // 저장된 엔티티는 같은 문제라도 프록시와 실제 객체처럼 인스턴스가 다를 수 있다
        PracticeProblem problem = PracticeProblem.builder().build();
        PracticeProblem sameIdProblem = PracticeProblem.builder().build();
        ReflectionTestUtils.setField(problem, "practiceProblemId", 1L);
        ReflectionTestUtils.setField(sameIdProblem, "practiceProblemId", 1L);

        PracticeScore score = scoreOf(submissionOf(problem), criteriaOf(sameIdProblem));

        assertThat(score.getPracticeCriteria().getPracticeProblem()).isSameAs(sameIdProblem);
    }

    private static PracticeScore scoreOf(PracticeSubmission submission, PracticeCriteria criteria) {
        return PracticeScore.builder()
                .practiceSubmission(submission)
                .practiceCriteria(criteria)
                .verdict(Verdict.MET)
                .score(40)
                .reason("근거")
                .build();
    }

    private static PracticeSubmission submissionOf(PracticeProblem problem) {
        return PracticeSubmission.builder().practiceProblem(problem).content("답안").build();
    }

    private static PracticeCriteria criteriaOf(PracticeProblem problem) {
        return PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.FIND)
                .item("응답 지연 값을 찾았는가")
                .expectedValue("1200ms")
                .maxScore(40)
                .build();
    }
}
