package com.slop.orot.domain.practice.entity;

import java.util.List;

// JUDGE 항목의 조건 하나에 대한 판정. no는 평가 기준 conditions 배열의 순서(1부터)
public record ConditionCheck(int no, boolean met, List<String> evidence) {
}
