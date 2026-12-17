package com.slop.orot.domain.user.dto;

/**
 * [USER-003] 문제 풀이 내역 한 줄이 어느 풀이인지.
 * 프론트는 이 값을 보고 상세 화면을 고른다.
 * COMPANY는 실무 풀이 상세(SUB-003, GET /api/submissions/{id}),
 * PRACTICE는 연습 이력 상세(PRAC-006, GET /api/practice/submissions/{id})로 간다.
 * */
public enum SolutionType {
    COMPANY,
    PRACTICE
}
