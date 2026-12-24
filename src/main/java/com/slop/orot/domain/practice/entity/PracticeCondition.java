package com.slop.orot.domain.practice.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

// JUDGE 항목의 채점 조건 하나. reason은 이 조건을 왜 확인하는지 참여자에게 보여 주는 설명이고, 아직 쓰지 않았으면 null
public record PracticeCondition(String text, String reason) {

    // 이유 없이 문장만 저장된 조건도 읽는다
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static PracticeCondition from(String text) {
        return new PracticeCondition(text, null);
    }
}
