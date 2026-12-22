package com.slop.orot.domain.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

// [EVAL-003] 필수 기준 전체에 대한 판정. met은 필수 내용을 모두 담았는지, evidences는 충족한 조건별 근거 문장, reason은 판단 이유
// 설명은 JSON schema에 담겨 모델에게 함께 간다.
public record RequiredVerdict(
        Boolean met,
        @JsonPropertyDescription("답안이 충족한 필수 조건마다 근거 하나씩. met=true면 모든 조건을 담고, 충족한 조건이 없을 때만 빈 배열")
        List<RequiredEvidence> evidences,
        @JsonPropertyDescription("한국어 한두 문장. met=true면 답안의 어떤 내용이 기준을 충족했는지, met=false면 무엇이 빠졌는지. 빈 문자열 금지")
        String reason
) {
    // evidences 없이 저장된 예전 평가를 읽을 때도 응답에는 빈 배열이 나가게 한다.
    public RequiredVerdict {
        evidences = evidences == null ? List.of() : evidences;
    }
}
