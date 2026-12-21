package com.slop.orot.domain.evaluation.dto;

// [EVAL-003] 평가 모델의 답변. 필수·탈락 기준마다 판정 하나씩 받고, 합격 여부는 코드가 판정한다.
public record LlmEvaluationResult(
        RequiredVerdict required,
        DisqualifyingVerdict disqualifying,
        String companySummary,
        String participantFeedback
) {
}
