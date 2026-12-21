package com.slop.orot.domain.evaluation.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CriteriaParserTest {

    private final CriteriaParser parser = new CriteriaParser();

    @Test
    @DisplayName("템플릿 제목 아래 줄을 필수·탈락·지침으로 나누고 목록 기호를 지운다")
    void parseTemplate() {
        EvaluationCriteria c = parser.parse("""
                ## 통과하려면 꼭 포함돼야 해요
                - 장애 원인을 로그 근거와 함께 설명한다
                2) 재발 방지책: 모니터링 알림 추가

                **이런 내용이 있으면 탈락이에요**
                * 운영 데이터를 삭제하자고 제안한다

                애매할 땐 이렇게 봐 주세요
                - 방향이 맞으면 통과
                """);

        assertThat(c.required()).containsExactly("장애 원인을 로그 근거와 함께 설명한다", "재발 방지책: 모니터링 알림 추가");
        assertThat(c.disqualifying()).containsExactly("운영 데이터를 삭제하자고 제안한다");
        assertThat(c.guidelines()).containsExactly("방향이 맞으면 통과");
    }

    @Test
    @DisplayName("제목 줄의 콜론 뒤 내용도 항목이고, 제목이 없으면 모두 필수 항목")
    void parseInlineAndNoHeader() {
        EvaluationCriteria inline = parser.parse("통과하려면 꼭 포함돼야 해요: 원인 분석\n이런 내용이 있으면 탈락이에요: 데이터 삭제");
        assertThat(inline.required()).containsExactly("원인 분석");
        assertThat(inline.disqualifying()).containsExactly("데이터 삭제");

        EvaluationCriteria plain = parser.parse("원인을 설명한다\n탈락 사유가 될 만한 위험을 짚는다");
        assertThat(plain.required()).containsExactly("원인을 설명한다", "탈락 사유가 될 만한 위험을 짚는다");
        assertThat(plain.disqualifying()).isEmpty();
    }

    @Test
    @DisplayName("제목만 있고 항목이 없으면 기준 전체를 필수 항목 하나로 본다")
    void fallbackToWholeCriteria() {
        EvaluationCriteria c = parser.parse("통과하려면 꼭 포함돼야 해요\n이런 내용이 있으면 탈락이에요");
        assertThat(c.required()).hasSize(1);
        assertThat(c.disqualifying()).isEmpty();
    }

    @Test
    @DisplayName("제목 없이 쓴 짧은 항목은 \"탈락\"으로 시작해도 제목으로 보지 않는다")
    void shortItemIsNotHeader() {
        EvaluationCriteria c = parser.parse("원인 분석\n탈락 위험 설명\n재발 방지책 제시");
        assertThat(c.required()).containsExactly("원인 분석", "탈락 위험 설명", "재발 방지책 제시");
        assertThat(c.disqualifying()).isEmpty();
    }

    @Test
    @DisplayName("목록 기호 뒤에 공백이 있을 때만 지우고, 소수점과 음수 부호는 남긴다")
    void keepNumbers() {
        EvaluationCriteria c = parser.parse("1.5초 이내 응답\n-1 이상의 정수만 허용\n1. 원인 분석\n- 재발 방지");
        assertThat(c.required()).containsExactly("1.5초 이내 응답", "-1 이상의 정수만 허용", "원인 분석", "재발 방지");
    }

    @Test
    @DisplayName("굵게 표시만 풀고 __init__ 같은 식별자와 코드 구간은 그대로 둔다")
    void keepIdentifiersAndCode() {
        EvaluationCriteria c = parser.parse("""
                **통과하려면 꼭 포함돼야 해요**
                - `__init__`에서 **연결 풀**을 만든다
                - __init__ 호출 순서를 설명한다
                - `a**b**c` 계산식을 쓴다
                **이런 내용이 있으면 탈락이에요**
                - 데이터 삭제
                """);
        assertThat(c.required()).containsExactly(
                "`__init__`에서 연결 풀을 만든다", "__init__ 호출 순서를 설명한다", "`a**b**c` 계산식을 쓴다");
        assertThat(c.disqualifying()).containsExactly("데이터 삭제");
    }

    @Test
    @DisplayName("문제 등록 화면의 가이드 틀을 그대로 쓰면 제목을 인식하고 기호만 있는 줄은 건너뛴다")
    void parseFrontendGuide() {
        EvaluationCriteria c = parser.parse("""
                통과하려면 꼭 포함돼야 해요
                - 장애 원인 분석
                -

                이런 내용이 있으면 탈락이에요
                - 데이터 삭제 제안
                -

                애매할 땐 이렇게 봐 주세요
                - 방향이 맞으면 통과
                - """);

        assertThat(c.required()).containsExactly("장애 원인 분석");
        assertThat(c.disqualifying()).containsExactly("데이터 삭제 제안");
        assertThat(c.guidelines()).containsExactly("방향이 맞으면 통과");
    }

    @Test
    @DisplayName("가이드 틀과 다른 짧은 제목은 제목으로 보지 않는다")
    void shortHeaderIsNotHeader() {
        EvaluationCriteria c = parser.parse("꼭 포함돼야 해요\n- 원인 분석\n탈락이에요\n- 데이터 삭제");
        assertThat(c.required()).containsExactly("꼭 포함돼야 해요", "원인 분석", "탈락이에요", "데이터 삭제");
        assertThat(c.disqualifying()).isEmpty();
    }
}
