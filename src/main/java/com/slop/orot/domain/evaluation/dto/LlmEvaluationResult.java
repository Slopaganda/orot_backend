package com.slop.orot.domain.evaluation.dto;

import java.util.List;

// [EVAL-003] 평가 모델의 답변. 합격 여부는 담지 않고 코드가 판정한다.
public record LlmEvaluationResult(
        List<RequiredItem> required,
        List<DisqualifyingItem> disqualifying,
        String companySummary,
        String participantFeedback
) {
}
