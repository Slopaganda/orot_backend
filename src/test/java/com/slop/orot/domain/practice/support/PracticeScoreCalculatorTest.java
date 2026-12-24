package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.ConditionCheck;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.Verdict;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PracticeScoreCalculatorTest {

    private static final String CONTENT = """
            ## 원인
            orders 테이블의 user_id에 인덱스가 없어 전체를 훑는다.

            ## 해결
            user_id에 인덱스를 추가하고,   실행 계획으로 확인한다.
            평균 응답은 3200ms에서 줄어들 것이다.
            """;

    private final PracticeScoreCalculator practiceScoreCalculator = new PracticeScoreCalculator();

    private final PracticeProblem problem = PracticeProblem.builder().passScore(60).build();
    private final PracticeSubmission submission = PracticeSubmission.builder()
            .practiceProblem(problem)
            .content(CONTENT)
            .build();

    @Test
    @DisplayName("JUDGE 항목은 조건을 모두 충족하면 MET이고 배점을 다 받는다")
    void judge_allMet_getsFullScore() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, judgeCriteria(10, 3), judgment(
                met(1, "user_id에 인덱스가 없어"), met(2, "인덱스를 추가"), met(3, "실행 계획으로 확인한다")));

        assertThat(score.getVerdict()).isEqualTo(Verdict.MET);
        assertThat(score.getScore()).isEqualTo(10);
        assertThat(score.getChecks()).extracting(ConditionCheck::met).containsExactly(true, true, true);
    }

    @Test
    @DisplayName("JUDGE 항목은 배점 × 충족 수 ÷ 조건 수를 반올림한다")
    void judge_partial_roundsScore() {
        // 10 × 1 ÷ 3 = 3.33 → 3
        assertThat(practiceScoreCalculator.calculate(submission, judgeCriteria(10, 3), judgment(
                met(1, "인덱스를 추가"), notMet(2), notMet(3))).getScore()).isEqualTo(3);

        // 10 × 2 ÷ 3 = 6.67 → 7
        assertThat(practiceScoreCalculator.calculate(submission, judgeCriteria(10, 3), judgment(
                met(1, "인덱스를 추가"), met(2, "실행 계획으로 확인한다"), notMet(3))).getScore()).isEqualTo(7);

        // 15 × 1 ÷ 2 = 7.5 → 8
        assertThat(practiceScoreCalculator.calculate(submission, judgeCriteria(15, 2), judgment(
                met(1, "인덱스를 추가"), notMet(2))).getScore()).isEqualTo(8);
    }

    @Test
    @DisplayName("JUDGE 항목은 일부만 충족하면 PARTIAL, 하나도 없으면 NONE이고 0점이다")
    void judge_verdictByMetCount() {
        PracticeScore partial = practiceScoreCalculator.calculate(submission, judgeCriteria(10, 2), judgment(
                met(1, "인덱스를 추가"), notMet(2)));
        PracticeScore none = practiceScoreCalculator.calculate(submission, judgeCriteria(10, 2), judgment(
                notMet(1), notMet(2)));

        assertThat(partial.getVerdict()).isEqualTo(Verdict.PARTIAL);
        assertThat(none.getVerdict()).isEqualTo(Verdict.NONE);
        assertThat(none.getScore()).isZero();
    }

    @Test
    @DisplayName("충족이라고 해도 인용이 답안에 없으면 불충족으로 바꾼다")
    void judge_evidenceNotInContent_becomesNotMet() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, judgeCriteria(10, 2), judgment(
                met(1, "인덱스를 추가"), met(2, "캐시를 도입한다")));

        assertThat(score.getChecks()).extracting(ConditionCheck::met).containsExactly(true, false);
        assertThat(score.getVerdict()).isEqualTo(Verdict.PARTIAL);
        assertThat(score.getScore()).isEqualTo(5);
    }

    @Test
    @DisplayName("인용 목록 중 하나라도 답안에 없으면 불충족이다")
    void judge_anyEvidenceMissing_becomesNotMet() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, judgeCriteria(10, 2), judgment(
                met(1, "인덱스를 추가", "캐시를 도입한다"), met(2, "인덱스를 추가", "실행 계획으로 확인한다")));

        assertThat(score.getChecks()).extracting(ConditionCheck::met).containsExactly(false, true);
    }

    @Test
    @DisplayName("충족이라고 해도 인용이 없거나 비어 있으면 불충족이다")
    void judge_emptyEvidence_becomesNotMet() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, judgeCriteria(10, 3), judgment(
                new ConditionCheck(1, true, List.of()),
                new ConditionCheck(2, true, null),
                new ConditionCheck(3, true, List.of("  "))));

        assertThat(score.getChecks()).extracting(ConditionCheck::met).containsExactly(false, false, false);
        assertThat(score.getVerdict()).isEqualTo(Verdict.NONE);
    }

    @Test
    @DisplayName("줄바꿈과 띄어쓰기 개수만 다른 인용은 답안에 있는 것으로 본다")
    void judge_whitespaceDifference_isQuoted() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, judgeCriteria(10, 2), judgment(
                met(1, "인덱스를 추가하고, 실행 계획으로 확인한다."),
                met(2, "실행 계획으로 확인한다.\n평균 응답은 3200ms에서")));

        assertThat(score.getVerdict()).isEqualTo(Verdict.MET);
    }

    @Test
    @DisplayName("조건별 결과는 번호 순서로 정리한다")
    void judge_sortsChecksByNo() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, judgeCriteria(10, 2), judgment(
                notMet(2), met(1, "인덱스를 추가")));

        assertThat(score.getChecks()).extracting(ConditionCheck::no).containsExactly(1, 2);
        assertThat(score.getChecks()).extracting(ConditionCheck::met).containsExactly(true, false);
    }

    @Test
    @DisplayName("조건별 결과의 개수나 번호가 채점 조건과 다르면 계산하지 않는다")
    void judge_checksMismatch_throws() {
        PracticeCriteria criteria = judgeCriteria(10, 3);

        assertThatThrownBy(() -> practiceScoreCalculator.calculate(submission, criteria, judgment(notMet(1), notMet(2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceScoreCalculator.calculate(submission, criteria, judgment(notMet(1), notMet(2), notMet(2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceScoreCalculator.calculate(submission, criteria, judgment(notMet(1), notMet(2), notMet(4))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceScoreCalculator.calculate(submission, criteria,
                new PracticeJudgment(1L, false, null, "근거")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("FIND 항목은 LLM이 찾았다고 하고 답안에 정답 값이 있으면 MET이고 배점을 받는다")
    void find_foundAndInContent_getsFullScore() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, findCriteria(20, "3200ms"),
                new PracticeJudgment(1L, true, null, "평균 응답 시간을 찾았다"));

        assertThat(score.getVerdict()).isEqualTo(Verdict.MET);
        assertThat(score.getScore()).isEqualTo(20);
        assertThat(score.getChecks()).isNull();
    }

    @Test
    @DisplayName("FIND 항목은 답안에 정답 값이 없으면 LLM 판정과 관계없이 NONE이고 0점이다")
    void find_notInContent_isNone() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, findCriteria(20, "850ms"),
                new PracticeJudgment(1L, true, null, "응답 시간을 찾았다"));

        assertThat(score.getVerdict()).isEqualTo(Verdict.NONE);
        assertThat(score.getScore()).isZero();
    }

    @Test
    @DisplayName("FIND 항목은 표기만 다른 정답 값도 MET이다")
    void find_sameValueInOtherNotation_isMet() {
        assertThat(findVerdict("40,000", "차이는 4만 원이다.")).isEqualTo(Verdict.MET);
        assertThat(findVerdict("40,000", "차이는 4천 원이다.")).isEqualTo(Verdict.NONE);
    }

    @Test
    @DisplayName("FIND 항목은 LLM이 찾았다고 해도 답안에 값이 없으면 찾았다는 이유를 저장하지 않는다")
    void find_notInContent_replacesReason() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, findCriteria(20, "850ms"),
                new PracticeJudgment(1L, true, null, "정답 값과 일치해요."));

        assertThat(score.getReason()).isEqualTo(PracticeScoreCalculator.VALUE_NOT_FOUND_REASON);
    }

    @Test
    @DisplayName("답안에 없는 인용은 저장하지 않는다")
    void judge_evidenceNotInContent_isNotSaved() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, judgeCriteria(10, 1), judgment(
                new ConditionCheck(1, false, List.of("인덱스를 추가", "캐시를 도입한다"))));

        assertThat(score.getChecks().get(0).evidence()).containsExactly("인덱스를 추가");
    }

    @Test
    @DisplayName("FIND 항목은 답안에 값이 있어도 LLM이 못 찾았다고 하면 NONE이다")
    void find_notFoundByLlm_isNone() {
        PracticeScore score = practiceScoreCalculator.calculate(submission, findCriteria(20, "3200ms"),
                new PracticeJudgment(1L, false, null, "값을 원인으로 짚지 않았다"));

        assertThat(score.getVerdict()).isEqualTo(Verdict.NONE);
        assertThat(score.getScore()).isZero();
    }

    @Test
    @DisplayName("FIND 항목은 정답 값이 더 긴 숫자의 일부로만 들어 있으면 NONE이다")
    void find_valueInsideLongerNumber_isNone() {
        assertThat(findVerdict("3200ms", "평균 응답은 13200ms다.")).isEqualTo(Verdict.NONE);
        assertThat(findVerdict("320", "평균 응답은 3200ms다.")).isEqualTo(Verdict.NONE);
        assertThat(findVerdict("200", "평균 응답은 3,200ms다.")).isEqualTo(Verdict.NONE);
        assertThat(findVerdict("5", "지연은 0.5초다.")).isEqualTo(Verdict.NONE);
        assertThat(findVerdict("3", "지연은 3.5초다.")).isEqualTo(Verdict.NONE);
    }

    @Test
    @DisplayName("FIND 항목은 정답 값 앞뒤가 숫자가 아니면 MET이다")
    void find_valueNotInsideLongerNumber_isMet() {
        assertThat(findVerdict("3200ms", "평균 응답은 3200ms다.")).isEqualTo(Verdict.MET);
        assertThat(findVerdict("3200", "3200")).isEqualTo(Verdict.MET);
        assertThat(findVerdict("3200", "평균(3200)이다. 다음은 5000이다.")).isEqualTo(Verdict.MET);
        assertThat(findVerdict("3200", "값은 3200, 5000 두 개다.")).isEqualTo(Verdict.MET);
        assertThat(findVerdict("3200", "값은 3200.")).isEqualTo(Verdict.MET);
        assertThat(findVerdict("3,200", "평균 응답은 3,200ms다.")).isEqualTo(Verdict.MET);
        assertThat(findVerdict("user_id", "orders의 user_id2가 아니라 user_id다.")).isEqualTo(Verdict.MET);
    }

    @Test
    @DisplayName("FIND 항목은 자릿수 쉼표가 있어도 없어도 같은 값으로 본다")
    void find_digitGroupingIgnored_isMet() {
        assertThat(findVerdict("1,180", "DB 쿼리가 초당 1180건으로 늘었다.")).isEqualTo(Verdict.MET);
        assertThat(findVerdict("4250000", "차이는 4,250,000원이다.")).isEqualTo(Verdict.MET);
        assertThat(findVerdict("1,180", "초당 11,180건이다.")).isEqualTo(Verdict.NONE);
        assertThat(findVerdict("1,18", "값은 1,18이다.")).isEqualTo(Verdict.MET);
    }

    @Test
    @DisplayName("FIND 항목은 더 긴 숫자와 정답 값이 함께 있으면 MET이다")
    void find_valueAlsoAppearsAlone_isMet() {
        assertThat(findVerdict("3200ms", "처음에는 13200ms였고 지금은 3200ms다.")).isEqualTo(Verdict.MET);
    }

    @Test
    @DisplayName("판정 근거가 없으면 계산하지 않는다")
    void blankReason_throws() {
        assertThatThrownBy(() -> practiceScoreCalculator.calculate(submission, findCriteria(20, "3200ms"),
                new PracticeJudgment(1L, true, null, " ")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private PracticeCriteria judgeCriteria(int maxScore, int conditionCount) {
        return PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.JUDGE)
                .item("원인과 해결 방법을 설명한다")
                .conditions(List.of("조건1", "조건2", "조건3", "조건4", "조건5").subList(0, conditionCount))
                .maxScore(maxScore)
                .build();
    }

    private PracticeCriteria findCriteria(int maxScore, String expectedValue) {
        return PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.FIND)
                .item("평균 응답 시간을 찾는다")
                .expectedValue(expectedValue)
                .maxScore(maxScore)
                .build();
    }

    private Verdict findVerdict(String expectedValue, String content) {
        PracticeSubmission practiceSubmission = PracticeSubmission.builder()
                .practiceProblem(problem)
                .content(content)
                .build();

        return practiceScoreCalculator.calculate(practiceSubmission, findCriteria(20, expectedValue),
                new PracticeJudgment(1L, true, null, "값을 찾았다")).getVerdict();
    }

    private static PracticeJudgment judgment(ConditionCheck... checks) {
        return new PracticeJudgment(1L, false, List.of(checks), "조건별로 판정했다");
    }

    private static ConditionCheck met(int no, String... evidence) {
        return new ConditionCheck(no, true, List.of(evidence));
    }

    private static ConditionCheck notMet(int no) {
        return new ConditionCheck(no, false, List.of());
    }
}
