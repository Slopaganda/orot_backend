package com.slop.orot.domain.evaluation.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CriteriaParserTest {

    private final CriteriaParser parser = new CriteriaParser();

    @Test
    @DisplayName("문제 등록 가이드 틀을 세 덩어리로 나누고, 덩어리 안은 줄바꿈과 목록 기호를 그대로 둔다")
    void parseFrontendGuide() {
        EvaluationCriteria c = parser.parse("""
                통과하려면 꼭 포함돼야 해요
                - 장애 원인 분석
                - 재발 방지책
                -

                이런 내용이 있으면 탈락이에요
                - 데이터 삭제 제안
                -

                애매할 땐 이렇게 봐 주세요
                - 방향이 맞으면 통과
                - """);

        assertThat(c.required()).isEqualTo("- 장애 원인 분석\n- 재발 방지책");
        assertThat(c.disqualifying()).isEqualTo("- 데이터 삭제 제안");
        assertThat(c.guidelines()).isEqualTo("- 방향이 맞으면 통과");
    }

    @Test
    @DisplayName("마크다운 제목·굵게 표시가 붙은 제목도 알아보고, 콜론 뒤 내용은 덩어리에 넣는다")
    void parseDecoratedAndInlineHeaders() {
        EvaluationCriteria c = parser.parse("""
                ## 통과하려면 꼭 포함돼야 해요
                - 원인 분석
                **이런 내용이 있으면 탈락이에요**
                * 운영 데이터 삭제
                """);
        assertThat(c.required()).isEqualTo("- 원인 분석");
        assertThat(c.disqualifying()).isEqualTo("* 운영 데이터 삭제");

        EvaluationCriteria inline = parser.parse("통과하려면 꼭 포함돼야 해요: 원인 분석\n이런 내용이 있으면 탈락이에요: 데이터 삭제");
        assertThat(inline.required()).isEqualTo("원인 분석");
        assertThat(inline.disqualifying()).isEqualTo("데이터 삭제");
        assertThat(inline.guidelines()).isEmpty();
    }

    @Test
    @DisplayName("제목이 없거나 가이드와 다른 짧은 제목이면 전체가 필수 덩어리다")
    void noHeaderIsRequired() {
        EvaluationCriteria c = parser.parse("꼭 포함돼야 해요\n- 원인 분석\n탈락이에요\n- 데이터 삭제");
        assertThat(c.required()).isEqualTo("꼭 포함돼야 해요\n- 원인 분석\n탈락이에요\n- 데이터 삭제");
        assertThat(c.disqualifying()).isEmpty();
    }

    @Test
    @DisplayName("제목만 있고 내용이 없으면 기준 전체를 필수 덩어리로 본다")
    void fallbackToWholeCriteria() {
        EvaluationCriteria c = parser.parse("통과하려면 꼭 포함돼야 해요\n이런 내용이 있으면 탈락이에요");
        assertThat(c.required()).isEqualTo("통과하려면 꼭 포함돼야 해요\n이런 내용이 있으면 탈락이에요");
        assertThat(c.disqualifying()).isEmpty();
    }

    @Test
    @DisplayName("기호만 있는 입력은 항목이 없고, 제목과 기호만 있으면 제목만 필수로 남긴다")
    void bulletOnlyLinesAreNotRestored() {
        EvaluationCriteria bulletsOnly = parser.parse("-\n1.");
        assertThat(bulletsOnly.required()).isEmpty();
        assertThat(bulletsOnly.disqualifying()).isEmpty();
        assertThat(bulletsOnly.guidelines()).isEmpty();

        EvaluationCriteria headerOnly = parser.parse("통과하려면 꼭 포함돼야 해요\n-");
        assertThat(headerOnly.required()).isEqualTo("통과하려면 꼭 포함돼야 해요");
        assertThat(headerOnly.disqualifying()).isEmpty();
    }

    @Test
    @DisplayName("필수 덩어리에 내용이 있으면 게시할 수 있는 기준이다")
    void hasRequiredContent() {
        assertThat(parser.hasRequiredContent("통과하려면 꼭 포함돼야 해요\n- 원인 분석")).isTrue();
        assertThat(parser.hasRequiredContent("통과하려면 꼭 포함돼야 해요: 원인 분석")).isTrue();
        // 제목이 없는 기준은 전체가 필수다.
        assertThat(parser.hasRequiredContent("원인 분석이 있어야 합니다.")).isTrue();
    }

    @Test
    @DisplayName("필수 덩어리가 비었거나 제목과 기호뿐이면 게시할 수 없는 기준이다")
    void hasNoRequiredContent() {
        String emptyGuide = """
                통과하려면 꼭 포함돼야 해요
                -

                이런 내용이 있으면 탈락이에요
                -

                애매할 땐 이렇게 봐 주세요
                - """;
        assertThat(parser.hasRequiredContent(emptyGuide)).isFalse();
        assertThat(parser.hasRequiredContent("이런 내용이 있으면 탈락이에요\n- 데이터 삭제")).isFalse();
        assertThat(parser.hasRequiredContent("애매할 땐 이렇게 봐 주세요\n- 방향이 맞으면 통과")).isFalse();
        assertThat(parser.hasRequiredContent("통과하려면 꼭 포함돼야 해요\n## \n---")).isFalse();
        assertThat(parser.hasRequiredContent("  \n")).isFalse();
        assertThat(parser.hasRequiredContent(null)).isFalse();
    }
}
