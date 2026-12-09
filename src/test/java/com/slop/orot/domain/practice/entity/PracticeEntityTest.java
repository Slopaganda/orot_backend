package com.slop.orot.domain.practice.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PracticeEntityTest {

    @ParameterizedTest
    @CsvSource({"MET, 3, 3", "PARTIAL, 3, 1.5", "NONE, 3, 0"})
    void 항목_점수는_판정_값에_배점을_곱한다(Verdict verdict, int maxScore, String expected) {
        PracticeCriteria criteria = PracticeCriteria.builder()
                .itemType(CriteriaType.FIND)
                .item("응답 지연 값을 찾았는가")
                .expectedValue("1200ms")
                .maxScore(maxScore)
                .build();

        PracticeScore score = PracticeScore.builder()
                .practiceCriteria(criteria)
                .verdict(verdict)
                .reason("근거")
                .build();

        assertThat(score.getScore()).isEqualByComparingTo(new BigDecimal(expected));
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
