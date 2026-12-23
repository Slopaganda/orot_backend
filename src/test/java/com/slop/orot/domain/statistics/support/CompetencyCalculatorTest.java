package com.slop.orot.domain.statistics.support;

import com.slop.orot.domain.practice.entity.Difficulty;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompetencyCalculatorTest {

    private static final LocalDateTime SUBMITTED_AT = LocalDateTime.of(2026, 12, 23, 12, 0);
    private final CompetencyCalculator calculator = new CompetencyCalculator();

    @ParameterizedTest
    @CsvSource({"BEGINNER,100", "INTERMEDIATE,200", "ADVANCED,400"})
    void 난이도별_숙련도를_내부_정수로_계산한다(Difficulty difficulty, int expected) {
        assertThat(calculate(practice(1, 1, difficulty, 100, true, SUBMITTED_AT)).proficiencyScore())
                .isEqualTo(expected);
    }

    @Test
    void 재도전은_최고_통과점수만_기여하고_조회_순서나_중복_입력에_영향받지_않는다() {
        List<EvaluatedProblem> evaluations = new ArrayList<>();
        int[] scores = {70, 80, 100, 90};
        int[] expectedTotals = {140, 160, 200, 200};
        for (int i = 0; i < scores.length; i++) {
            evaluations.add(practice(i + 1, 1, Difficulty.INTERMEDIATE, scores[i], true, SUBMITTED_AT));
            assertThat(calculator.calculate(evaluations).getFirst().proficiencyScore()).isEqualTo(expectedTotals[i]);
        }
        List<CalculatedCompetency> expected = calculator.calculate(evaluations);
        Collections.reverse(evaluations);
        evaluations.add(evaluations.getFirst());
        assertThat(calculator.calculate(evaluations)).isEqualTo(expected);
        assertThat(expected.getFirst().interestScore()).isEqualTo(3);
        assertThat(expected.getFirst().practiceCount()).isEqualTo(4);
    }

    @Test
    void 정상_미통과는_숙련도가_없지만_관심도와_풀이수는_계산한다() {
        CalculatedCompetency actual = calculate(practice(1, 1, Difficulty.ADVANCED, 59, false, SUBMITTED_AT));
        assertThat(actual).isEqualTo(new CalculatedCompetency(1L, 0, 3, 1, 0, 0));
    }

    @Test
    void 미통과_고득점이_통과_최고점수를_덮어쓰지_않는다() {
        CalculatedCompetency actual = calculate(
                practice(1, 1, Difficulty.INTERMEDIATE, 70, true, SUBMITTED_AT),
                practice(2, 1, Difficulty.INTERMEDIATE, 90, false, SUBMITTED_AT));
        assertThat(actual.proficiencyScore()).isEqualTo(140);
        assertThat(actual.passedCount()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6})
    void 기업_통과는_총_300을_균등분배하고_각_분야의_관심도는_전부_지급한다(int fieldCount) {
        List<Long> fields = LongStream.rangeClosed(1, fieldCount).boxed().toList();
        List<CalculatedCompetency> actual = calculator.calculate(List.of(company(1, 1, fields, true, SUBMITTED_AT)));
        assertThat(actual).hasSize(fieldCount).allSatisfy(field -> {
            assertThat(field.proficiencyScore()).isEqualTo(300 / fieldCount);
            assertThat(field.interestScore()).isEqualTo(3);
            assertThat(field.companyCount()).isEqualTo(1);
        });
        assertThat(actual.stream().mapToInt(CalculatedCompetency::proficiencyScore).sum()).isEqualTo(300);
    }

    @Test
    void 서로_다른_문제타입의_같은_ID는_별개이고_하루_활동은_합쳐서_한번이다() {
        CalculatedCompetency actual = calculate(
                practice(1, 1, Difficulty.BEGINNER, 100, true, SUBMITTED_AT),
                company(1, 1, List.of(1L), true, SUBMITTED_AT));
        assertThat(actual).isEqualTo(new CalculatedCompetency(1L, 400, 5, 1, 1, 2));
    }

    @Test
    void 제출일의_자정을_넘으면_같은_문제라도_하루_활동점수를_다시_받는다() {
        LocalDateTime beforeMidnight = SUBMITTED_AT.toLocalDate().atTime(23, 59, 59);
        CalculatedCompetency actual = calculate(
                practice(1, 1, Difficulty.BEGINNER, 50, false, beforeMidnight),
                practice(2, 1, Difficulty.BEGINNER, 50, false, beforeMidnight.plusSeconds(1)));
        assertThat(actual.interestScore()).isEqualTo(4);
    }

    @Test
    void 관심도는_100이_상한이고_숙련도는_10000을_넘어_누적한다() {
        List<EvaluatedProblem> evaluations = LongStream.rangeClosed(1, 60)
                .mapToObj(id -> practice(id, id, Difficulty.ADVANCED, 100, true, SUBMITTED_AT.plusDays(id)))
                .toList();
        CalculatedCompetency actual = calculator.calculate(evaluations).getFirst();
        assertThat(actual.proficiencyScore()).isEqualTo(24000);
        assertThat(actual.interestScore()).isEqualTo(100);
    }

    @Test
    void 평가가_없으면_역량_행을_만들_대상이_없다() {
        assertThat(calculator.calculate(List.of())).isEmpty();
    }

    @Test
    void 같은_평가의_서로_다른_결과를_조용히_덮어쓰지_않는다() {
        assertThatThrownBy(() -> calculate(
                practice(1, 1, Difficulty.BEGINNER, 60, true, SUBMITTED_AT),
                practice(1, 1, Difficulty.BEGINNER, 80, true, SUBMITTED_AT)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 기업_미통과도_각_분야의_관심도에_반영한다() {
        var actual = calculator.calculate(List.of(company(1, 1, List.of(1L, 2L), false, SUBMITTED_AT)));
        assertThat(actual).hasSize(2).allSatisfy(field -> {
                    assertThat(field.proficiencyScore()).isZero();
                    assertThat(field.interestScore()).isEqualTo(3);
                });
        assertThat(actual).extracting(CalculatedCompetency::fieldId).containsExactly(1L, 2L);
    }

    private CalculatedCompetency calculate(EvaluatedProblem... evaluations) {
        return calculator.calculate(List.of(evaluations)).getFirst();
    }

    private EvaluatedProblem practice(long evaluationId, long problemId, Difficulty difficulty,
                                      int score, boolean passed, LocalDateTime submittedAt) {
        return new EvaluatedProblem(ProblemType.PRACTICE, evaluationId, problemId, List.of(1L),
                difficulty, score, passed, submittedAt);
    }

    private EvaluatedProblem company(long evaluationId, long problemId, List<Long> fields,
                                     boolean passed, LocalDateTime submittedAt) {
        return new EvaluatedProblem(ProblemType.COMPANY, evaluationId, problemId, fields,
                null, 0, passed, submittedAt);
    }
}
