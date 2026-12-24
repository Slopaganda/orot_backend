package com.slop.orot.domain.headhunt.dto;

/**
 * 인재 목록의 정렬.
 */
public enum TalentSort {
    RECENT,            // 최근에 통과한 순
    PRACTICE_COUNT,    // 연습 통과 수가 많은 순
    SUBMISSION_COUNT,  // 실무 통과 수가 많은 순
    AVERAGE_SCORE      // 연습 평균 점수가 높은 순
}
