package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.ConditionCheck;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static com.slop.orot.domain.practice.support.PracticeHiddenValueMasker.EMPTY_REASON;
import static com.slop.orot.domain.practice.support.PracticeHiddenValueMasker.EMPTY_SUMMARY;
import static org.assertj.core.api.Assertions.assertThat;

class PracticeHiddenValueMaskerTest {

    private final PracticeHiddenValueMasker masker = new PracticeHiddenValueMasker();

    @Test
    @DisplayName("답안에 없는 정답 값이 든 문장은 판정 근거와 총평에서 뺀다")
    void masksValueMissingFromAnswer() {
        List<PracticeCriteria> criteria = List.of(find(1L, "3020"), judge(2L));
        String content = "인덱스가 없어서 느리다.";

        List<PracticeJudgment> masked = masker.maskJudgments(List.of(
                new PracticeJudgment(1L, false, null, "원인은 잘 찾았어요. 3020이라는 수치를 언급하지 않았어요."),
                new PracticeJudgment(2L, false, List.of(new ConditionCheck(1, false, List.of())), "3020ms가 근거예요.")),
                criteria, content);

        assertThat(masked.get(0).reason()).isEqualTo("원인은 잘 찾았어요.");
        assertThat(masked.get(1).reason()).isEqualTo(EMPTY_REASON);
        assertThat(masker.maskSummary("정답은 3,020이에요.", criteria, content)).isEqualTo(EMPTY_SUMMARY);
    }

    @Test
    @DisplayName("찾기 항목의 이유를 모두 빼면 값을 확인하지 못했다고 알려 준다")
    void emptyFindReason() {
        List<PracticeJudgment> masked = masker.maskJudgments(
                List.of(new PracticeJudgment(1L, false, null, "정답은 3020이에요.")), List.of(find(1L, "3020")), "느리다.");

        assertThat(masked.get(0).reason()).isEqualTo(PracticeHiddenValueMasker.EMPTY_FIND_REASON);
    }

    @Test
    @DisplayName("문장을 빼면 바로 뒤 문장의 이어 주는 말도 뺀다")
    void removesConnectiveAfterRemovedSentence() {
        List<PracticeCriteria> criteria = List.of(find(1L, "3020"));

        assertThat(masker.maskSummary("정답은 3020이에요. 따라서 설명이 부족해요. 다만 방향은 좋아요.", criteria, "느리다."))
                .isEqualTo("설명이 부족해요. 다만 방향은 좋아요.");
        assertThat(masker.maskSummary("방향은 좋아요. 다만 설명이 부족해요. 정답은 3020이에요.", criteria, "느리다."))
                .isEqualTo("방향은 좋아요. 다만 설명이 부족해요.");
    }

    @Test
    @DisplayName("다른 표기로 쓴 정답 값도 뺀다")
    void masksValueInOtherNotation() {
        List<PracticeCriteria> criteria = List.of(find(1L, "40,000"));

        assertThat(masker.maskSummary("방향은 좋아요. 정답은 4만 원이에요.", criteria, "비용이 늘었다."))
                .isEqualTo("방향은 좋아요.");
    }

    @Test
    @DisplayName("참여자가 다른 표기로 적은 값은 빼지 않는다")
    void keepsValueWrittenInOtherNotation() {
        assertThat(masker.maskSummary("40,000원을 찾았어요.", List.of(find(1L, "40,000")), "차이는 4만 원이다."))
                .isEqualTo("40,000원을 찾았어요.");
    }

    @Test
    @DisplayName("참여자가 답안에 적은 값은 가리지 않는다")
    void keepsValueWrittenInAnswer() {
        List<PracticeCriteria> criteria = List.of(find(1L, "3020"));
        List<PracticeJudgment> judgments = List.of(new PracticeJudgment(1L, true, null, "3020을 찾았어요."));

        assertThat(masker.maskJudgments(judgments, criteria, "가장 느린 구간은 3020ms다.")).isEqualTo(judgments);
        assertThat(masker.maskSummary("3020을 찾았어요.", criteria, "3020ms")).isEqualTo("3020을 찾았어요.");
    }

    @Test
    @DisplayName("답안에 정답 값이 더 긴 숫자의 일부로만 있으면 아는 값으로 보지 않는다")
    void longerNumberInAnswerIsNotTheValue() {
        List<PracticeCriteria> criteria = List.of(find(1L, "3020"));

        assertThat(masker.maskSummary("정답은 3020이다", criteria, "13020ms가 걸린다"))
                .isEqualTo(EMPTY_SUMMARY);
    }

    @Test
    @DisplayName("더 긴 숫자의 일부는 가리지 않는다")
    void doesNotMaskPartOfLongerNumber() {
        List<PracticeCriteria> criteria = List.of(find(1L, "20"));

        assertThat(masker.maskSummary("2026년 기준 120ms예요. 정답은 20이에요.", criteria, "답안"))
                .isEqualTo("2026년 기준 120ms예요.");
    }

    @Test
    @DisplayName("단위가 붙은 값은 띄어쓰기, 대소문자, 단위를 뗀 숫자도 가린다")
    void masksUnitVariants() {
        List<PracticeCriteria> criteria = List.of(find(1L, "3200ms"));

        for (String value : List.of("3200 MS", "3200ms", "3,200")) {
            assertThat(masker.maskSummary("정답은 " + value + "예요.", criteria, "답안")).isEqualTo(EMPTY_SUMMARY);
        }
    }

    @Test
    @DisplayName("판단 항목만 있으면 판정을 그대로 돌려준다")
    void noFindCriteria_returnsAsIs() {
        List<PracticeJudgment> judgments = List.of(new PracticeJudgment(2L, false, List.of(), "근거"));

        assertThat(masker.maskJudgments(judgments, List.of(judge(2L)), "답안")).isSameAs(judgments);
    }

    private static PracticeCriteria find(Long id, String expectedValue) {
        PracticeCriteria criteria = PracticeCriteria.builder()
                .itemType(CriteriaType.FIND).item("값을 찾는다").expectedValue(expectedValue).maxScore(40).build();
        ReflectionTestUtils.setField(criteria, "practiceCriteriaId", id);
        return criteria;
    }

    private static PracticeCriteria judge(Long id) {
        PracticeCriteria criteria = PracticeCriteria.builder()
                .itemType(CriteriaType.JUDGE).item("판단한다").conditions(List.of("조건")).maxScore(60).build();
        ReflectionTestUtils.setField(criteria, "practiceCriteriaId", id);
        return criteria;
    }

    @Test
    @DisplayName("정답에 자릿수 쉼표가 있어도 없어도 쉼표를 뺀 표기와 넣은 표기를 모두 가린다")
    void masksValueWithOrWithoutDigitGroupComma() {
        String content = "인덱스가 없어서 느리다.";

        for (String expectedValue : List.of("1,180", "1180")) {
            List<PracticeCriteria> criteria = List.of(find(1L, expectedValue));

            assertThat(masker.maskSummary("정답은 1180이라고 볼 수 있어요.", criteria, content))
                    .isEqualTo(EMPTY_SUMMARY);
            assertThat(masker.maskSummary("정답은 1,180이라고 볼 수 있어요.", criteria, content))
                    .isEqualTo(EMPTY_SUMMARY);
            assertThat(masker.maskSummary("11180건과 1,1800건은 다른 값이에요.", criteria, content))
                    .isEqualTo("11180건과 1,1800건은 다른 값이에요.");
        }
    }
}
