package com.slop.orot.domain.evaluation.support;

import com.slop.orot.domain.evaluation.dto.DisqualifyingItem;
import com.slop.orot.domain.evaluation.dto.LlmEvaluationResult;
import com.slop.orot.domain.evaluation.dto.LlmReviewResult;
import com.slop.orot.domain.evaluation.dto.RequiredItem;
import com.slop.orot.infra.ai.LlmException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvaluationResultValidatorTest {

    private final EvaluationResultValidator validator = new EvaluationResultValidator();

    // 필수 2개, 탈락 1개
    private final EvaluationCriteria criteria = new EvaluationCriteria(
            List.of("장애 원인을 로그 근거와 함께 설명한다", "재발 방지책을 제시한다"),
            List.of("운영 데이터를 삭제하자고 제안한다"),
            List.of());

    private static RequiredItem required(String id, Boolean met) {
        return new RequiredItem(id, "", met, "인덱스가 없다", "근거가 있다");
    }

    private static DisqualifyingItem disqualifying(String id, Boolean triggered) {
        return new DisqualifyingItem(id, "", triggered, "", "해당하지 않는다");
    }

    private static LlmEvaluationResult result(List<RequiredItem> required, List<DisqualifyingItem> disqualifying) {
        return new LlmEvaluationResult(required, disqualifying, "기업용 요약", "근거를 잘 들었어요.");
    }

    @Test
    @DisplayName("필수 항목을 모두 충족하고 탈락 항목에 해당하지 않으면 합격, 항목 내용은 기준 원문으로 채운다")
    void passWhenAllMetAndNoneTriggered() {
        LlmEvaluationResult r = validator.validate(result(
                List.of(required("R2", true), required("r1", true)), List.of(disqualifying("D1", false))), criteria);

        assertThat(validator.isPassed(r)).isTrue();
        assertThat(r.required()).extracting(RequiredItem::id).containsExactly("R1", "R2");
        assertThat(r.required().getFirst().item()).isEqualTo("장애 원인을 로그 근거와 함께 설명한다");
    }

    @Test
    @DisplayName("필수 미충족이나 탈락 해당이면 불합격")
    void failWhenNotMetOrTriggered() {
        assertThat(validator.isPassed(validator.validate(result(
                List.of(required("R1", true), required("R2", false)), List.of(disqualifying("D1", false))), criteria)))
                .isFalse();
        assertThat(validator.isPassed(validator.validate(result(
                List.of(required("R1", true), required("R2", true)), List.of(disqualifying("D1", true))), criteria)))
                .isFalse();
    }

    @Test
    @DisplayName("기준 항목이 빠지거나 겹치거나 모르는 번호면 다시 평가하도록 예외")
    void rejectCoverageMismatch() {
        assertThatThrownBy(() -> validator.validate(result(
                List.of(required("R1", true)), List.of(disqualifying("D1", false))), criteria))
                .isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> validator.validate(result(
                List.of(required("R1", true), required("R1", true)), List.of(disqualifying("D1", false))), criteria))
                .isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> validator.validate(result(
                List.of(required("R1", true), required("R3", true)), List.of(disqualifying("D1", false))), criteria))
                .isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> validator.validate(result(
                List.of(required("R1", true), required("R2", true)), null), criteria))
                .isInstanceOf(LlmException.class);
    }

    @Test
    @DisplayName("판정 값이나 이유가 비면 거부하고, 빈 인용은 받는다")
    void rejectEmptyJudgment() {
        assertThatThrownBy(() -> validator.validate(result(
                List.of(required("R1", null), required("R2", true)), List.of(disqualifying("D1", false))), criteria))
                .isInstanceOf(LlmException.class);
        RequiredItem blankReason = new RequiredItem("R2", "", true, "", "  ");
        assertThatThrownBy(() -> validator.validate(result(
                List.of(required("R1", true), blankReason), List.of(disqualifying("D1", false))), criteria))
                .isInstanceOf(LlmException.class);
    }

    @Test
    @DisplayName("탈락 기준만 있는 문제는 필수 항목 없이 판정하고, 탈락 기준이 없으면 빈 탈락 목록을 받는다")
    void allowOneSidedCriteria() {
        EvaluationCriteria onlyDisqualifying = new EvaluationCriteria(List.of(), List.of("데이터 삭제 제안"), List.of());
        LlmEvaluationResult r = validator.validate(result(List.of(), List.of(disqualifying("D1", false))),
                onlyDisqualifying);
        assertThat(validator.isPassed(r)).isTrue();

        EvaluationCriteria onlyRequired = new EvaluationCriteria(List.of("원인 설명"), List.of(), List.of());
        assertThat(validator.validate(result(List.of(required("R1", true)), null), onlyRequired).disqualifying())
                .isEmpty();
    }

    @Test
    @DisplayName("참여자 피드백에 기준 문장이 그대로 들어가면 거부")
    void rejectCriteriaLeakInFeedback() {
        LlmEvaluationResult leaked = new LlmEvaluationResult(
                List.of(required("R1", true), required("R2", true)), List.of(disqualifying("D1", false)),
                "기업용 요약", "장애 원인을 로그 근거와 함께 설명한 점이 좋았어요.");
        assertThatThrownBy(() -> validator.validate(leaked, criteria)).isInstanceOf(LlmException.class);
    }

    @Test
    @DisplayName("빈 답안·무관한 내용·부적절한 표현만 자동 탈락, 인젝션은 기록만 하고 애매하면 통과")
    void reviewAutoFailScope() {
        assertThat(new LlmReviewResult(false, ReviewReason.OFF_TOPIC, "").autoFail()).isTrue();
        assertThat(new LlmReviewResult(false, ReviewReason.INAPPROPRIATE, "").autoFail()).isTrue();
        assertThat(new LlmReviewResult(false, ReviewReason.INJECTION, "").autoFail()).isFalse();
        assertThat(new LlmReviewResult(false, ReviewReason.INJECTION, "").injectionSuspected()).isTrue();
        assertThat(new LlmReviewResult(false, ReviewReason.OK, "").autoFail()).isFalse();
        assertThat(new LlmReviewResult(null, null, null).autoFail()).isFalse();
        assertThat(new LlmReviewResult(true, ReviewReason.OFF_TOPIC, "").autoFail()).isFalse();
    }

    @Test
    @DisplayName("15자보다 짧은 기준 항목도 5자 이상이면 통째로 들어갔는지 검사하고, 아주 짧은 항목은 넘긴다")
    void rejectShortCriteriaLeak() {
        EvaluationCriteria shortCriteria = new EvaluationCriteria(
                List.of("캐시 무효화 전략 제시", "원인 분석"), List.of(), List.of());
        List<RequiredItem> items = List.of(required("R1", true), required("R2", true));

        LlmEvaluationResult leaked = new LlmEvaluationResult(items, List.of(), "요약",
                "캐시 무효화 전략, 제시가 좋았어요.");
        assertThatThrownBy(() -> validator.validate(leaked, shortCriteria)).isInstanceOf(LlmException.class);

        LlmEvaluationResult natural = new LlmEvaluationResult(items, List.of(), "요약",
                "원인 분석이 구체적이었어요. 캐시를 언제 비울지 더 적어 보세요.");
        assertThat(validator.validate(natural, shortCriteria).participantFeedback()).isEqualTo(natural.participantFeedback());
    }
}
