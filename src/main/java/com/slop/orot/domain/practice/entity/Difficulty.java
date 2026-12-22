package com.slop.orot.domain.practice.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Difficulty {

    BEGINNER(3000, 60, 10),
    INTERMEDIATE(5000, 90, 20),
    ADVANCED(8000, 120, 30);

    // 이 난이도의 문제에 낼 수 있는 답안의 최대 글자 수
    private final int maxAnswerLength;
    // 이 난이도로 만드는 문제의 예상 풀이 시간(분). 노션 출제 시험에서 쓴 값을 따른다
    private final int estimatedMinutes;
    // 이 난이도의 문제를 처음 통과하면 받는 마을 포인트
    private final int point;
}
