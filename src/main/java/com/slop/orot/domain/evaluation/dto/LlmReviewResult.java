package com.slop.orot.domain.evaluation.dto;

import com.slop.orot.domain.evaluation.support.ReviewReason;

// [EVAL-002] 1차 검토 모델의 답변
public record LlmReviewResult(
        Boolean suitable,
        ReviewReason reason,
        String detail
) {
    // 애매한 답(값이 빠졌거나 suitable과 reason이 어긋남)은 평가할 수 있는 답안으로 본다.
    public boolean rejected() {
        return Boolean.FALSE.equals(suitable) && reason != null && reason != ReviewReason.OK;
    }
}
