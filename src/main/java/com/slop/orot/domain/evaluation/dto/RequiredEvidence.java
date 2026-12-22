package com.slop.orot.domain.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

// [EVAL-003] 필수 기준의 조건 하나와 그 근거. 조건은 평가 모델이 기준을 읽고 나눈다. 합격 여부에는 쓰지 않는다.
// 설명은 JSON schema에 담겨 모델에게 함께 간다.
public record RequiredEvidence(
        @JsonPropertyDescription("답안이 충족한 필수 조건의 짧은 이름. 한국어 한 구절, 번호를 붙이지 않음")
        String point,
        @JsonPropertyDescription("이 조건을 충족한 답안 문장 하나. 답안에서 글자 그대로 복사")
        String quote
) {
}
