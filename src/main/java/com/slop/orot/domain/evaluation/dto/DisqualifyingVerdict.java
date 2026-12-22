package com.slop.orot.domain.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

// [EVAL-003] 탈락 기준 전체에 대한 판정. triggered가 true면 답안이 탈락 내용에 해당한다.
// 설명은 JSON schema에 담겨 모델에게 함께 간다.
public record DisqualifyingVerdict(
        Boolean triggered,
        @JsonPropertyDescription("탈락 내용에 해당하는 답안 문장 하나. triggered=true면 반드시 옮기고, 옮길 문장이 없을 때만 빈 문자열")
        String quote,
        @JsonPropertyDescription("한국어 한두 문장. 탈락 내용에 해당하거나 해당하지 않는다고 본 이유. 빈 문자열 금지")
        String reason
) {
}
