package com.slop.orot.domain.evaluation.support;

// [EVAL-003] 기업 평가 기준을 제목 기준으로 나눈 세 덩어리. 줄로 쪼개지 않고 원문 그대로 담고, 없는 덩어리는 빈 문자열이다.
public record EvaluationCriteria(
        String required,
        String disqualifying,
        String guidelines
) {
}
