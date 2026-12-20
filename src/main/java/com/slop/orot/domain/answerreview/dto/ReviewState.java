package com.slop.orot.domain.answerreview.dto;

// [MATCH-001] 마감한 문제의 답안 검토 상태. 저장하지 않고 조회할 때 계산한다.
// 제출(SUBMITTED)이나 평가 중(EVALUATING)인 풀이가 하나라도 남아 있으면 EVALUATING, 없으면 REVIEWABLE
public enum ReviewState {
    EVALUATING, REVIEWABLE
}
