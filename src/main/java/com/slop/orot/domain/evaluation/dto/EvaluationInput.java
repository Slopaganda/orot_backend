package com.slop.orot.domain.evaluation.dto;

// 평가에 쓰는 값. LLM을 기다리는 동안 엔티티를 들고 있지 않도록 트랜잭션 안에서 꺼내 둔다.
public record EvaluationInput(
        Long evaluationId,
        String content,
        String situation,
        String requirement,
        String criteria
) {
}
