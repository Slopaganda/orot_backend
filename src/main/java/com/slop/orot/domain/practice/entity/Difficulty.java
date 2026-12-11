package com.slop.orot.domain.practice.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Difficulty {

    BEGINNER(3000),
    INTERMEDIATE(5000),
    ADVANCED(8000);

    // 이 난이도의 문제에 낼 수 있는 답안의 최대 글자 수
    private final int maxAnswerLength;
}
