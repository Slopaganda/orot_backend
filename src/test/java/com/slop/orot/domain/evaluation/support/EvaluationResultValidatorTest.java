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

    private static RequiredItem required(boolean met) {
        return new RequiredItem("원인 분석", met, "인덱스가 없다", "근거");
    }

    private static DisqualifyingItem disqualifying(boolean triggered) {
        return new DisqualifyingItem("데이터 삭제 제안", triggered, "", "근거");
    }

    private static LlmEvaluationResult result(List<RequiredItem> required, List<DisqualifyingItem> disqualifying) {
        return new LlmEvaluationResult(required, disqualifying, "기업용 요약", "참여자용 피드백");
    }

    @Test
    @DisplayName("필수 항목을 모두 충족하고 탈락 항목에 해당하지 않으면 합격")
    void passWhenAllMetAndNoneTriggered() {
        LlmEvaluationResult r = validator.validate(result(List.of(required(true), required(true)), List.of(disqualifying(false))));
        assertThat(validator.isPassed(r)).isTrue();
    }

    @Test
    @DisplayName("필수 항목 하나라도 못 채우면 불합격")
    void failWhenRequiredNotMet() {
        LlmEvaluationResult r = validator.validate(result(List.of(required(true), required(false)), List.of()));
        assertThat(validator.isPassed(r)).isFalse();
    }

    @Test
    @DisplayName("탈락 항목에 해당하면 필수 항목을 채워도 불합격")
    void failWhenDisqualified() {
        LlmEvaluationResult r = validator.validate(result(List.of(required(true)), List.of(disqualifying(true))));
        assertThat(validator.isPassed(r)).isFalse();
    }

    @Test
    @DisplayName("탈락 항목이 빠진 답변은 빈 목록으로 채운다")
    void fillMissingDisqualifying() {
        LlmEvaluationResult r = validator.validate(result(List.of(required(true)), null));
        assertThat(r.disqualifying()).isEmpty();
        assertThat(validator.isPassed(r)).isTrue();
    }

    @Test
    @DisplayName("필수 항목이 없거나 판정 값이 비면 다시 평가하도록 예외")
    void rejectBrokenAnswer() {
        assertThatThrownBy(() -> validator.validate(result(List.of(), List.of())))
                .isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> validator.validate(result(
                List.of(new RequiredItem("원인 분석", null, "", "")), List.of())))
                .isInstanceOf(LlmException.class);
    }

    @Test
    @DisplayName("검토 답변이 애매하면 평가할 수 있는 답안으로 본다")
    void ambiguousReviewIsSuitable() {
        assertThat(new LlmReviewResult(false, ReviewReason.INJECTION, "").rejected()).isTrue();
        assertThat(new LlmReviewResult(false, ReviewReason.OK, "").rejected()).isFalse();
        assertThat(new LlmReviewResult(null, null, null).rejected()).isFalse();
        assertThat(new LlmReviewResult(true, ReviewReason.OFF_TOPIC, "").rejected()).isFalse();
    }
}
