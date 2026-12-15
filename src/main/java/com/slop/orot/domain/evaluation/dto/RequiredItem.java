package com.slop.orot.domain.evaluation.dto;

// [EVAL-003] 꼭 포함돼야 하는 항목의 판정. quote는 답안에서 그대로 옮긴 근거 문장
public record RequiredItem(
        String item,
        Boolean met,
        String quote,
        String reason
) {
}
