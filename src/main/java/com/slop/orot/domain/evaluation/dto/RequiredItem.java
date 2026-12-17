package com.slop.orot.domain.evaluation.dto;

// [EVAL-003] 꼭 포함돼야 하는 항목의 판정. id는 코드가 붙인 번호(R1, R2...), quote는 답안에서 그대로 옮긴 근거 문장
public record RequiredItem(
        String id,
        String item,
        Boolean met,
        String quote,
        String reason
) {
}
