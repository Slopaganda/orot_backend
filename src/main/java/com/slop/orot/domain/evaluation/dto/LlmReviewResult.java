package com.slop.orot.domain.evaluation.dto;

import com.slop.orot.domain.evaluation.support.ReviewReason;

// [EVAL-002] 1차 검토 모델의 답변
public record LlmReviewResult(
        Boolean suitable,
        ReviewReason reason,
        String detail
) {
    // 터무니없는 답안만 자동 탈락. 애매한 답(값이 빠졌거나 suitable과 reason이 어긋남)은 통과시킨다.
    public boolean autoFail() {
        return Boolean.FALSE.equals(suitable) && reason != null && reason != ReviewReason.OK;
    }
}
