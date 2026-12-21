package com.slop.orot.domain.evaluation.dto;

// [EVAL-003] 탈락 기준 전체에 대한 판정. triggered가 true면 답안이 탈락 내용에 해당한다.
public record DisqualifyingVerdict(
        Boolean triggered,
        String quote,
        String reason
) {
}
