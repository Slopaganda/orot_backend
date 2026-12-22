package com.slop.orot.domain.evaluation.support;

import com.slop.orot.domain.evaluation.dto.DisqualifyingVerdict;
import com.slop.orot.domain.evaluation.dto.LlmEvaluationResult;
import com.slop.orot.domain.evaluation.dto.LlmReviewResult;
import com.slop.orot.domain.evaluation.dto.RequiredEvidence;
import com.slop.orot.domain.evaluation.dto.RequiredVerdict;
import com.slop.orot.infra.ai.LlmException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvaluationResultValidatorTest {

    private final EvaluationResultValidator validator = new EvaluationResultValidator();

    private final EvaluationCriteria criteria = new EvaluationCriteria(
            "- 장애 원인을 로그 근거와 함께 설명한다\n- 재발 방지책을 제시한다", "- 운영 데이터를 삭제하자고 제안한다", "");

    private static RequiredVerdict required(Boolean met) {
        return new RequiredVerdict(met, List.of(new RequiredEvidence("원인 설명", "인덱스가 없다")), "근거가 있다");
    }

    private static DisqualifyingVerdict disqualifying(Boolean triggered) {
        return new DisqualifyingVerdict(triggered, null, "해당하지 않는다");
    }

    private static LlmEvaluationResult result(RequiredVerdict required, DisqualifyingVerdict disqualifying) {
        return new LlmEvaluationResult(required, disqualifying, "기업용 요약", "근거를 잘 들었어요.");
    }

    @Test
    @DisplayName("필수를 충족하고 탈락에 해당하지 않으면 합격, 빈 인용은 빈 문자열로 받는다")
    void passWhenMetAndNotTriggered() {
        LlmEvaluationResult r = validator.validate(result(required(true), disqualifying(false)), criteria);

        assertThat(validator.isPassed(r)).isTrue();
        assertThat(r.disqualifying().quote()).isEmpty();
    }

    @Test
    @DisplayName("필수 미충족이나 탈락 해당이면 불합격")
    void failWhenNotMetOrTriggered() {
        assertThat(validator.isPassed(validator.validate(result(required(false), disqualifying(false)), criteria)))
                .isFalse();
        assertThat(validator.isPassed(validator.validate(result(required(true), disqualifying(true)), criteria)))
                .isFalse();
    }

    @Test
    @DisplayName("기준에 있는 덩어리의 판정이나 판정 값이 없으면 다시 평가하도록 예외")
    void rejectMissingOrEmptyVerdict() {
        assertThatThrownBy(() -> validator.validate(result(null, disqualifying(false)), criteria))
                .isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> validator.validate(result(required(true), null), criteria))
                .isInstanceOf(LlmException.class);
        assertThatThrownBy(() -> validator.validate(result(required(null), disqualifying(false)), criteria))
                .isInstanceOf(LlmException.class);
    }

    @Test
    @DisplayName("이유·인용·요약·피드백이 비어도 빈 문자열로 저장하고, 합격 여부는 판정 값대로다")
    void keepEmptyTexts() {
        LlmEvaluationResult passed = validator.validate(new LlmEvaluationResult(
                new RequiredVerdict(true, null, "  "), new DisqualifyingVerdict(false, "", null), "", null), criteria);
        assertThat(passed).isEqualTo(new LlmEvaluationResult(
                new RequiredVerdict(true, List.of(), ""), new DisqualifyingVerdict(false, "", ""), "", ""));
        assertThat(validator.isPassed(passed)).isTrue();

        LlmEvaluationResult failed = validator.validate(new LlmEvaluationResult(
                new RequiredVerdict(false, List.of(), ""), disqualifying(false), "", ""), criteria);
        assertThat(validator.isPassed(failed)).isFalse();
    }

    @Test
    @DisplayName("근거는 순서대로 모두 남기고, 일부 값만 비면 빈 문자열로 두며, 모두 빈 근거만 버린다")
    void keepEvidences() {
        List<RequiredEvidence> evidences = Arrays.asList(
                new RequiredEvidence("원인 설명", "인덱스가 없다"), null,
                new RequiredEvidence("재발 방지", null), new RequiredEvidence(" ", ""),
                new RequiredEvidence("", "알림을 추가한다"));

        LlmEvaluationResult r = validator.validate(
                result(new RequiredVerdict(true, evidences, "이유"), disqualifying(false)), criteria);

        assertThat(r.required().evidences()).containsExactly(
                new RequiredEvidence("원인 설명", "인덱스가 없다"),
                new RequiredEvidence("재발 방지", ""),
                new RequiredEvidence("", "알림을 추가한다"));
        assertThat(validator.isPassed(r)).isTrue();
    }

    @Test
    @DisplayName("기준에 없는 덩어리의 판정은 버리고 판정 없이 통과로 본다")
    void allowOneSidedCriteria() {
        EvaluationCriteria onlyDisqualifying = new EvaluationCriteria("", "데이터 삭제 제안", "");
        LlmEvaluationResult r = validator.validate(result(required(false), disqualifying(false)), onlyDisqualifying);
        assertThat(r.required()).isNull();
        assertThat(validator.isPassed(r)).isTrue();

        EvaluationCriteria onlyRequired = new EvaluationCriteria("원인 설명", "", "");
        LlmEvaluationResult r2 = validator.validate(result(required(true), disqualifying(true)), onlyRequired);
        assertThat(r2.disqualifying()).isNull();
        assertThat(validator.isPassed(r2)).isTrue();
    }

    @Test
    @DisplayName("의미 없음·전혀 무관·욕설 위주만 자동 탈락, 애매하면 통과")
    void reviewAutoFailScope() {
        assertThat(new LlmReviewResult(false, ReviewReason.MEANINGLESS, "").autoFail()).isTrue();
        assertThat(new LlmReviewResult(false, ReviewReason.UNRELATED, "").autoFail()).isTrue();
        assertThat(new LlmReviewResult(false, ReviewReason.ABUSIVE, "").autoFail()).isTrue();
        assertThat(new LlmReviewResult(false, ReviewReason.OK, "").autoFail()).isFalse();
        assertThat(new LlmReviewResult(false, null, "").autoFail()).isFalse();
        assertThat(new LlmReviewResult(null, null, null).autoFail()).isFalse();
        assertThat(new LlmReviewResult(true, ReviewReason.UNRELATED, "").autoFail()).isFalse();
    }
}
