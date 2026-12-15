package com.slop.orot.domain.evaluation.dto;

// [EVAL-003] 탈락 항목의 판정. triggered가 true면 답안이 이 항목에 해당한다.
public record DisqualifyingItem(
        String item,
        Boolean triggered,
        String quote,
        String reason
) {
}
