package com.slop.orot.domain.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

// [EVAL-003] 필수 기준 전체에 대한 판정. met은 필수 내용을 모두 담았는지, quote는 답안에서 그대로 옮긴 근거 문장, reason은 판단 이유
// 설명은 JSON schema에 담겨 모델에게 함께 간다.
public record RequiredVerdict(
        Boolean met,
        @JsonPropertyDescription("판정 근거가 되는 답안 문장 하나. met=true면 반드시 옮기고, 옮길 문장이 없을 때만 빈 문자열")
        String quote,
        @JsonPropertyDescription("한국어 한두 문장. met=true면 답안의 어떤 내용이 기준을 충족했는지, met=false면 무엇이 빠졌는지. 빈 문자열 금지")
        String reason
) {
}
