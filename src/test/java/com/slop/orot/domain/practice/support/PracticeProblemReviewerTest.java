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
                "350,000 + 20,000 = 370,000",
                "108,000 + 72,000 = 180,000",
                "180,000 - 72,000 = 108,000",
                "200,000 + 150,000 = 350,000",
                "350,000 > 180,000",
                "370,000 > 350,000"));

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
    @DisplayName("백분율은 자료에도 %로 적혀 있어야 하고, 마이너스가 붙은 자료 숫자는 양수의 근거가 아니다")
    void review_percentAndSign() {
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("60% < 72,000"))))
                .isEmpty();
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("3% < 72,000"))))
                .singleElement().asString().contains("3%");

        // 두 식을 따로 검수한다. 걸린 이유에는 식이 그대로 들어가므로, 한꺼번에 검수하면 "-45,000 < 72,000"이 걸려도
        // "45,000 < 72,000"이라는 글자가 들어 있어 어느 식이 걸렸는지 구별하지 못한다.
        String negativeOnly = "전월 대비 차이: -45,000\n";
        assertThat(reviewer.review(withMoreMaterial(negativeOnly, List.of("45,000 < 72,000")))).hasSize(1);
        assertThat(reviewer.review(withMoreMaterial(negativeOnly, List.of("-45,000 < 72,000")))).isEmpty();
    }

    @Test
    @DisplayName("버전, 시각, 날짜처럼 기호로 이어진 숫자 덩어리는 계산식 숫자의 근거가 아니다")
    void review_numberChunks() {
        String chunks = "배포 버전 10.0.2\n장애 시작 14:02:05\n점검일 2026-03-12\n접속 주소 10.20.3.14\n기준 9건\n";

        assertThat(reviewer.review(withMoreMaterial(chunks, List.of("10 > 9"))))
                .singleElement().asString().contains("숫자 10");
        assertThat(reviewer.review(withMoreMaterial(chunks, List.of("14 > 9")))).hasSize(1);
        assertThat(reviewer.review(withMoreMaterial(chunks, List.of("2026 > 9")))).hasSize(1);
        // 같은 숫자가 평범한 숫자로 따로 적혀 있으면 근거가 된다.
        assertThat(reviewer.review(withMoreMaterial(chunks + "재시도 10회\n", List.of("10 > 9")))).isEmpty();
    }

    @Test
    @DisplayName("숫자를 괄호로 감싸도 계산 결과와 단위 환산 숫자로 인정한다")
    void review_parenthesizedLiteral() {
        String more = "전체 9건 중 실패 3건\n";
        assertThat(reviewer.review(withMoreMaterial(more, List.of("3 / 9 = (33.3)%", "33.3% < 60%")))).isEmpty();
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("72,000 / (1,000) = 72")))).isEmpty();
        // 계산이 든 괄호 안의 숫자는 환산 숫자가 아니다.
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("72,000 / (1,000 + 0) = 72")))).hasSize(1);
        // "(40)%"는 40%다. 자료의 40명은 근거가 아니다.
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("(40)% < 60%"))))
                .singleElement().asString().contains("숫자 40%가");
    }

    @Test
    @DisplayName("지수로 쓴 숫자의 일부는 계산식 숫자의 근거가 아니다")
    void review_exponent() {
        for (String exponent : List.of("1e-3%", "1E+3%", "1.5e3%", "2e3%")) {
            assertThat(reviewer.review(withMoreMaterial("측정 오류율: " + exponent + "\n", List.of("3% < 60%"))))
                    .as(exponent).singleElement().asString().contains("숫자 3%가");
        }
        assertThat(reviewer.review(withMoreMaterial("측정 오류율: 3%\n", List.of("3% < 60%")))).isEmpty();
        assertThat(reviewer.review(withMoreMaterial("측정 오류율: 0.001%\n", List.of("0.001% < 60%")))).isEmpty();
    }

    // 기본 초안의 마지막 자료 뒤에 글을 덧붙인 초안
    private static PracticeProblemDraft withMoreMaterial(String text, List<String> formulas) {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        return new PracticeProblemDraft(valid.title(), PracticeProblemDraftFixture.SITUATION + text,
                valid.requirement(), valid.clues(), formulas, valid.estimatedMinutes(), valid.passScore(), valid.criteria());
    }

    @Test
    @DisplayName("단위 환산 숫자는 곱셈·나눗셈에 쓸 때만 자료에 없어도 된다. 서버가 붙인 자료 번호는 자료 숫자가 아니다")
    void review_unitConstantAndMaterialNumber() {
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("1000 > 365")))).hasSize(1);
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("72,000 / 1000 = 72")))).isEmpty();
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("3 < 72,000"))))
                .singleElement().asString().contains("숫자 3가");
        // 환산 숫자만으로 만든 결과(1,440)는 근거가 되지 않고, 환산 숫자만 쓴 식은 자료를 확인하지 않는다
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("60 * 24 = 1,440", "1,440 < 72,000"))))
                .hasSize(2);
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("60 * 24 > 7 * 12"))))
                .singleElement().asString().contains("하나도 없습니다");
    }

    @Test
    @DisplayName("자료에 실제로 적힌 숫자는 단위 환산 숫자와 값이 같아도 자료의 숫자로 본다")
    void review_unitConstantWrittenInSituation() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        String situation = PracticeProblemDraftFixture.SITUATION + "\n회의는 60분씩 2회 열었고 처리 기준은 100건입니다.";

        // 60과 2가 자료에 있으므로 120은 자료의 숫자로 계산한 결과다.
        assertThat(reviewer.review(withSituation(valid, situation, List.of("60 * 2 = 120", "120 > 100")))).isEmpty();
        // 환산 숫자와 값이 같은 숫자만 쓴 식도 그 숫자가 자료에 있으면 자료를 확인하는 식이다.
        assertThat(reviewer.review(withSituation(valid, situation, List.of("60 * 2 > 100 / 2")))).isEmpty();
        // 자료에 60분, 2회가 없으면 같은 식이 걸린다.
        assertThat(reviewer.review(withSituation(valid, valid.situation(), List.of("60 * 24 = 1,440"))))
                .singleElement().asString().contains("1,440");
    }

    @Test
    @DisplayName("자료의 백분율은 %를 뗀 숫자의 근거가 아니다")
    void review_percentIsNotPlainNumber() {
        // 자료에는 60%와 40명이 있다. 60은 없다.
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("40 < 60"))))
                .singleElement().asString().contains("숫자 60가");
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("40 > 60%")))).isEmpty();
        // 거꾸로 자료의 40명은 40%의 근거가 아니다.
        assertThat(reviewer.review(PracticeProblemDraftFixture.withFormulas(List.of("40% < 60%"))))
                .singleElement().asString().contains("숫자 40%가");
        // 표에서 숫자와 % 사이를 탭으로 띄워도 백분율로 읽는다.
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        String tabbed = PracticeProblemDraftFixture.SITUATION + "전환율\t37\t%\n";
        assertThat(reviewer.review(withSituation(valid, tabbed, List.of("37 < 40"))))
                .singleElement().asString().contains("숫자 37가");
        assertThat(reviewer.review(withSituation(valid, tabbed, List.of("37% < 60%")))).isEmpty();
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

    @Test
    @DisplayName("서버가 붙인 머리글은 단서 인용의 근거가 아니다. 자료 제목은 LLM이 쓴 글이라 인용할 수 있다")
    void review_clueQuotesSectionHeader() {
        assertThat(reviewer.review(withQuote("자료 1."))).singleElement().asString().contains("출제 의도의 단서", "자료 1.");
        assertThat(reviewer.review(withQuote("상황"))).singleElement().asString().contains("출제 의도의 단서");
        assertThat(reviewer.review(withQuote("자료 2. 정산 규칙"))).singleElement().asString().contains("출제 의도의 단서");
        assertThat(reviewer.review(withQuote("정산 규칙"))).isEmpty();
        assertThat(reviewer.review(withQuote("정산 규칙\n강사정산금은 실결제액의 60%입니다."))).isEmpty();
    }

    private PracticeProblemDraft withQuote(String quote) {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        return new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                List.of(new PracticeClueDraft(quote, "ID 103의 정산금이 규칙과 다르다.")),
                valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());
    }

    private PracticeProblemDraft withSituation(PracticeProblemDraft valid, String situation, List<String> formulas) {
        return new PracticeProblemDraft(valid.title(), situation, valid.requirement(), valid.clues(), formulas,
                valid.estimatedMinutes(), valid.passScore(), valid.criteria());
    }
}
