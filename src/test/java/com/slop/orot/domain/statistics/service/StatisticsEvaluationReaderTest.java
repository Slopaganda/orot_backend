package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.statistics.repository.CompanyEvaluationData;
import com.slop.orot.domain.statistics.repository.PracticeEvaluationData;
import com.slop.orot.domain.statistics.repository.StatisticsEvaluationRepository;
import com.slop.orot.domain.statistics.support.ProblemType;
import com.slop.orot.domain.statistics.support.CompetencyCalculator;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class StatisticsEvaluationReaderTest {

    private static final LocalDateTime SUBMITTED = LocalDateTime.of(2026, 12, 23, 12, 0);
    private final StatisticsEvaluationRepository repository = mock(StatisticsEvaluationRepository.class);
    private final StatisticsEvaluationReader reader = new StatisticsEvaluationReader(repository);

    @Test
    void 분야별_기업_행을_평가_한_건으로_묶고_연습과_구분한다() {
        given(repository.findCompletedPractice(31L)).willReturn(List.of(
                new PracticeEvaluationData(1L, 1L, 1L, Difficulty.INTERMEDIATE, 80, true, SUBMITTED)));
        given(repository.findCompletedCompany(31L)).willReturn(List.of(
                new CompanyEvaluationData(1L, 1L, 1L, false, SUBMITTED),
                new CompanyEvaluationData(1L, 1L, 2L, false, SUBMITTED)));

        var actual = reader.readCompleted(31L);

        assertThat(actual).hasSize(2);
        assertThat(actual.getFirst().type()).isEqualTo(ProblemType.PRACTICE);
        assertThat(actual.getFirst().submittedAt()).isEqualTo(SUBMITTED);
        assertThat(actual.getLast().type()).isEqualTo(ProblemType.COMPANY);
        assertThat(actual.getLast().fieldIds()).containsExactly(1L, 2L);
        assertThat(actual.getLast().passed()).isFalse();
    }

    @Test
    void 완료된_기업평가에_분야가_없으면_통계에서_조용히_누락시키지_않는다() {
        given(repository.findCompletedCompany(31L)).willReturn(List.of(
                new CompanyEvaluationData(1L, 1L, null, true, SUBMITTED)));

        assertThatThrownBy(() -> reader.readCompleted(31L)).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FIELD_NOT_FOUND));
    }

    @Test
    void 완료된_연습평가의_분야_누락도_공통_예외로_전달한다() {
        given(repository.findCompletedPractice(31L)).willReturn(List.of(
                new PracticeEvaluationData(1L, 1L, null, Difficulty.BEGINNER, 80, true, SUBMITTED)));

        assertThatThrownBy(() -> reader.readCompleted(31L)).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FIELD_NOT_FOUND));
    }

    @Test
    void 기업_통과_한_건의_두_분야는_각각_150점과_풀이수_1을_얻는다() {
        given(repository.findCompletedCompany(31L)).willReturn(List.of(
                new CompanyEvaluationData(1L, 1L, 1L, true, SUBMITTED),
                new CompanyEvaluationData(1L, 1L, 2L, true, SUBMITTED)));

        var actual = new CompetencyCalculator().calculate(reader.readCompleted(31L));

        assertThat(actual).hasSize(2).allSatisfy(field -> {
            assertThat(field.proficiencyScore()).isEqualTo(150);
            assertThat(field.companyCount()).isEqualTo(1);
        });
    }
}
