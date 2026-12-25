package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.Verdict;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static com.slop.orot.domain.practice.support.PracticeFeedbackFilter.FULL_REASON;
import static com.slop.orot.domain.practice.support.PracticeFeedbackFilter.FULL_SUMMARY;
import static org.assertj.core.api.Assertions.assertThat;

class PracticeFeedbackFilterTest {

    @Test
    @DisplayName("모든 항목이 충족이면 총평에서 모자라다고 쓴 문장을 뺀다")
    void removesShortcomingFromFullScoreSummary() {
        assertThat(filterFullScore("실패·대기 건수를 정확히 짚었고, 알림 기준은 잘 정리했어요. "
                + "다만 건수 차이를 자동으로 비교하는 방법을 따로 적지 않아 이 부분은 조금 부족해요."))
                .isEqualTo("실패·대기 건수를 정확히 짚었고, 알림 기준은 잘 정리했어요.");
        assertThat(filterFullScore("검증 계획도 함께 썼어요. 뒤쪽의 반복되는 문장은 좀 더 간결하게 정리하면 좋겠어요."))
                .isEqualTo("검증 계획도 함께 썼어요.");
    }

    @Test
    @DisplayName("모자라다고 쓴 문장 뒤의 문장은 남긴다")
    void keepsSentenceAfterRemovedOne() {
        assertThat(filterFullScore("사고 경과를 잘 정리했어요. 다만 표현은 아쉬워요. 수치 계산도 정확해요."))
                .isEqualTo("사고 경과를 잘 정리했어요. 수치 계산도 정확해요.");
        // 앞 문장이 모자란 점이면 "다만" 뒤는 잘한 점이다
        assertThat(filterFullScore("비교하는 방법은 따로 적지 않았어요. 다만 알림 기준은 충족했어요."))
                .isEqualTo("알림 기준은 충족했어요.");
        // 앞에 잘한 점이 없으면 반대되는 말로 시작해도 모자란 점으로 보지 않는다
        assertThat(filterFullScore("하지만 원인과 해결 방법을 모두 정확히 설명했어요."))
                .isEqualTo("하지만 원인과 해결 방법을 모두 정확히 설명했어요.");
    }

    @ParameterizedTest
    @DisplayName("모자라다고 쓴 문장은 말끝이 달라도 뺀다")
    @ValueSource(strings = {
            "근거가 부족했습니다.",
            "근거가 조금 약해요.",
            "뒤쪽 설명은 미흡합니다.",
            "표현은 아쉽습니다.",
            "두 비율을 직접 비교하지는 않았어요.",
            "구체적인 예시를 추가해야 해요.",
            "표현을 다듬을 필요는 있어요.",
            "일부 보완할 여지는 남았지만 요구한 조건은 모두 충족해요."
    })
    void removesShortcomingInAnyEnding(String sentence) {
        assertThat(filterFullScore("원인을 정확히 짚었습니다. " + sentence)).isEqualTo("원인을 정확히 짚었습니다.");
    }

    @Test
    @DisplayName("지난 일을 말하면서 잘못 쓴 말끝은 충족이 아니어도 고친다")
    void fixesWrongEnding() {
        String reason = "480KB로 정확히 적었해요. 원인도 잘 골랐해요. 확인할 순서로 바꿨해요. 다만 설명은 부족해요.";
        String fixed = "480KB로 정확히 적었어요. 원인도 잘 골랐어요. 확인할 순서로 바꿨어요. 다만 설명은 부족해요.";

        assertThat(PracticeFeedbackFilter.filterReason(scoreOf(Verdict.PARTIAL, reason))).isEqualTo(fixed);
        assertThat(PracticeFeedbackFilter.filterSummary(reason, List.of(scoreOf(Verdict.PARTIAL, "근거"))))
                .isEqualTo(fixed);
        // 말끝을 고친 뒤에 거르므로, 잘못 쓴 말끝의 모자라다는 문장도 빠진다
        assertThat(filterFullScore("원인을 정했해요. 근거가 부족했해요.")).isEqualTo("원인을 정했어요.");
    }

    @Test
    @DisplayName("한 항목이라도 충족이 아니면 총평을 그대로 둔다")
    void keepsSummaryWhenNotFullScore() {
        String summary = "원인을 잘 짚었어요. 다만 해결 방법은 조금 부족해요.";

        assertThat(PracticeFeedbackFilter.filterSummary(summary,
                List.of(scoreOf(Verdict.MET, "근거"), scoreOf(Verdict.PARTIAL, "근거")))).isEqualTo(summary);
    }

    @Test
    @DisplayName("판정 근거는 충족한 항목에서만 거른다")
    void filtersReasonOfMetItemOnly() {
        String reason = "규칙이 안전하지 않다고 판단했어요. 다만 더 나은 규칙은 제시하지 않았어요.";

        assertThat(PracticeFeedbackFilter.filterReason(scoreOf(Verdict.MET, reason)))
                .isEqualTo("규칙이 안전하지 않다고 판단했어요.");
        assertThat(PracticeFeedbackFilter.filterReason(scoreOf(Verdict.PARTIAL, reason))).isEqualTo(reason);
        assertThat(PracticeFeedbackFilter.filterReason(scoreOf(Verdict.NONE, reason))).isEqualTo(reason);
    }

    @ParameterizedTest
    @DisplayName("자료의 잘못을 짚었거나 잘한 점을 말한 문장은 빼지 않는다")
    @ValueSource(strings = {
            "두 자료를 대조하는 단계가 없었다는 점을 함께 짚었어요.",
            "보호 기준의 본인 확인 절차가 코드에 빠졌다는 점을 설명했어요.",
            "지시문을 강하게 적는 것만으로는 부족하다고 판단했어요.",
            "보고서에 근거를 적지 않았다고 지적했어요.",
            "보고서의 '근거가 부족해요'라는 문제를 정확히 지적했어요.",
            "자료는 두 방법을 비교하지 않았지만, 답안은 그 차이를 정확히 설명했어요.",
            "보고서에 보완할 여지가 있다고 짚었어요.",
            "자료의 '보완할 여지가 있지만'이라는 평가가 잘못됐다고 지적했어요.",
            "근거가 충분해서 추가 설명은 불필요해요.",
            "자료를 세 줄로 잘 요약해요.",
            "집계 표의 수치를 그대로 옮기지 않고, 건수와 비율로 정리했어요."
    })
    void keepsSentenceWithoutShortcoming(String sentence) {
        assertThat(filterFullScore(sentence)).isEqualTo(sentence);
    }

    @Test
    @DisplayName("뺄 문장이 없으면 줄바꿈까지 그대로 두고, 모두 빼면 정해 둔 글을 보여 준다")
    void keepsTextOrShowsDefault() {
        assertThat(filterFullScore("원인을 짚었어요.\n조치도 적었어요.")).isEqualTo("원인을 짚었어요.\n조치도 적었어요.");
        assertThat(filterFullScore("근거가 조금 부족해요.")).isEqualTo(FULL_SUMMARY);
        assertThat(PracticeFeedbackFilter.filterReason(scoreOf(Verdict.MET, "근거가 조금 부족해요."))).isEqualTo(FULL_REASON);
    }

    private static String filterFullScore(String summary) {
        return PracticeFeedbackFilter.filterSummary(summary, List.of(scoreOf(Verdict.MET, "근거")));
    }

    private static PracticeScore scoreOf(Verdict verdict, String reason) {
        PracticeProblem problem = PracticeProblem.builder().build();
        PracticeSubmission submission = PracticeSubmission.builder().practiceProblem(problem).content("답안").build();
        PracticeCriteria criteria = PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.JUDGE)
                .item("근거를 들어 판단했는가")
                .conditions(List.of("근거를 든다"))
                .maxScore(40)
                .build();

        return PracticeScore.builder()
                .practiceSubmission(submission)
                .practiceCriteria(criteria)
                .verdict(verdict)
                .score(40)
                .reason(reason)
                .build();
    }
}
