package com.slop.orot.domain.practice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * LLM이 만든 연습 문제 초안. 형식 검증과 검수를 거친 뒤 엔티티로 저장한다.
 *
 * @param title 문제 제목
 * @param situation 상황과 자료. 참여자에게 보인다
 * @param requirement 과제와 제출물. 참여자에게 보인다
 * @param clues 자료에 심어 둔 단서(출제 의도). 참여자에게 보이지 않는다
 * @param formulas 자료 속 숫자 관계 계산식, 한 줄에 하나. 참여자에게 보이지 않는다
 * @param estimatedMinutes 예상 풀이 시간(분)
 * @param passScore 통과 기준 점수(100점 만점)
 * @param criteria 평가 기준표
 * */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PracticeProblemDraft(
        String title,
        String situation,
        String requirement,
        List<PracticeClueDraft> clues,
        List<String> formulas,
        @JsonProperty("estimated_minutes") Integer estimatedMinutes,
        @JsonProperty("pass_score") Integer passScore,
        List<PracticeCriteriaDraft> criteria
) {

    /**
     * 출제 의도의 단서 하나
     *
     * @param quote 단서가 있는 자료의 글. 문제 자료에 그대로 있어야 한다
     * @param meaning 단서가 무엇이고 왜 중요한지
     * */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PracticeClueDraft(String quote, String meaning) { }

    /**
     * 평가 항목 하나
     *
     * @param itemType FIND 또는 JUDGE
     * @param item 평가 기준. 참여자에게 보인다
     * @param expectedValue FIND 항목의 정답 값. JUDGE면 빈 글
     * @param conditions JUDGE 항목의 채점 조건. FIND면 빈 배열
     * @param maxScore 배점
     * */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PracticeCriteriaDraft(
            @JsonProperty("item_type") String itemType,
            String item,
            @JsonProperty("expected_value") String expectedValue,
            List<String> conditions,
            @JsonProperty("max_score") Integer maxScore
    ) { }
}
