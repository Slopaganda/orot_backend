package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeClueDraft;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PracticeProblemReviewerTest {

    private final PracticeProblemReviewer reviewer = new PracticeProblemReviewer();

    @Test
    @DisplayName("계산식과 단서가 자료와 맞으면 검수 사유가 없다")
    void review_valid() {
        assertThat(reviewer.review(PracticeProblemDraftFixture.valid())).isEmpty();
    }

    @Test
    @DisplayName("계산 결과가 적힌 관계와 다르면 걸린다 (LLM이 모순이 아닌 것을 모순이라고 적은 경우)")
    void review_wrongRelation() {
        PracticeProblemDraft draft = PracticeProblemDraftFixture.withFormulas(List.of("150,000 - 10,000 != 140,000"));

        assertThat(reviewer.review(draft))
                .singleElement()
                .asString()
                .contains("계산식이 맞지 않습니다", "왼쪽 140000", "오른쪽 140000");
    }

    @Test
    @DisplayName("상황의 전제가 숫자와 맞지 않으면 걸린다")
    void review_wrongPremise() {
        PracticeProblemDraft draft = PracticeProblemDraftFixture.withFormulas(List.of("108,000 > 180,000"));

        assertThat(reviewer.review(draft)).anyMatch(reason -> reason.contains("계산식이 맞지 않습니다"));
    }

    @Test
    @DisplayName("계산식의 숫자가 자료에 없으면 걸린다. 백분율 같은 단위 숫자는 괜찮다")
    void review_numberNotInSituation() {
        PracticeProblemDraft draft = PracticeProblemDraftFixture.withFormulas(List.of("90,000 * 2 = 180,000"));

        assertThat(reviewer.review(draft))
                .singleElement()
                .asString()
                .contains("90,000")
                .doesNotContain("숫자 90,000, 2");
    }

    @Test
    @DisplayName("자료의 숫자로 맞게 계산한 결과는 자료에 없어도 다른 계산식에 쓸 수 있다")
    void review_derivedResult() {
        PracticeProblemDraft draft = PracticeProblemDraftFixture.withFormulas(List.of(
                "108,000 != 72,000 + 30,000",
                "108,000 + 72,000 = 180,000",
                "180,000 - 72,000 = 108,000",
                "200,000 + 150,000 = 350,000",
                "350,000 > 180,000"));

        assertThat(reviewer.review(draft))
                .singleElement()
                .asString()
                .contains("30,000");
    }

    @Test
    @DisplayName("계산 결과가 아니라 계산에 넣은 숫자가 자료에 없으면 계산이 맞아도 걸린다")
    void review_inventedOperand() {
        PracticeProblemDraft draft = PracticeProblemDraftFixture.withFormulas(List.of(
                "45,000 * 4 = 180,000",
                "45,000 + 5,000 = 50,000"));

        assertThat(reviewer.review(draft)).hasSize(2);
    }

    @Test
    @DisplayName("자료에 없는 숫자는 자기 자신과 같다는 식으로 근거를 만들 수 없다")
    void review_selfReference() {
        PracticeProblemDraft draft = PracticeProblemDraftFixture.withFormulas(List.of(
                "90,000 = 90,000",
                "90,000 * 2 = 180,000"));

        assertThat(reviewer.review(draft)).hasSize(2).allMatch(reason -> reason.contains("90,000"));
    }

    @Test
    @DisplayName("자료의 양수를 음수로 바꿔 쓰면 걸리고, 자료 숫자로 계산한 음수 결과는 인정한다")
    void review_sign() {
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("-72,000 < 140,000"))))
                .singleElement().asString().contains("-72,000");
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of(
                "72,000 - 140,000 = -68,000",
                "-68,000 < 108,000")))).isEmpty();
    }

    @Test
    @DisplayName("출제 의도의 단서가 자료에 없으면 걸린다")
    void review_clueNotInSituation() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                List.of(new PracticeClueDraft("ID 102의 강사정산금이 비어 있다", "정산금이 빠졌다.")),
                valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        assertThat(reviewer.review(draft)).anyMatch(reason -> reason.contains("출제 의도의 단서"));
    }
}
