package com.slop.orot.domain.evaluation.dto;

// [EVAL-003] 필수 기준 전체에 대한 판정. met은 필수 내용을 모두 담았는지, quote는 답안에서 그대로 옮긴 근거 문장, reason은 판단 이유
public record RequiredVerdict(
        Boolean met,
        String quote,
        String reason
) {
}
