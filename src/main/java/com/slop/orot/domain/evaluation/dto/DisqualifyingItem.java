package com.slop.orot.domain.evaluation.dto;

// [EVAL-003] 탈락 항목의 판정. id는 코드가 붙인 번호(D1, D2...), triggered가 true면 답안이 이 항목에 해당한다.
public record DisqualifyingItem(
        String id,
        String item,
        Boolean triggered,
        String quote,
        String reason
) {
}
