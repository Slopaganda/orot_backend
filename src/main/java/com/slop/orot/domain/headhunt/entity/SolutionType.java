package com.slop.orot.domain.headhunt.entity;

/**
 * 기업에 보여 주는 풀이의 종류. 연습 풀이와 실무 풀이는 번호가 겹칠 수 있어 항상 종류와 함께 쓴다.
 */
public enum SolutionType {
    PRACTICE,   // 연습 풀이 (practice_submission_id)
    SUBMISSION  // 실무 풀이 (submission_id)
}
