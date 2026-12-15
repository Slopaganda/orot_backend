package com.slop.orot.domain.evaluation.dto;

import com.slop.orot.domain.evaluation.support.ReviewReason;

// [EVAL-002] 1차 검토 모델의 답변
public record LlmReviewResult(
        Boolean suitable,
        ReviewReason reason,
        String detail
) {
    // 자동 탈락은 빈 답안·무관한 내용·부적절한 표현만. 애매한 답(값이 빠졌거나 suitable과 reason이 어긋남)은 통과시킨다.
    public boolean autoFail() {
        return Boolean.FALSE.equals(suitable)
                && (reason == ReviewReason.EMPTY || reason == ReviewReason.OFF_TOPIC || reason == ReviewReason.INAPPROPRIATE);
    }

    // 인젝션 의심은 탈락시키지 않고 기록만 한 뒤 기준 평가로 넘긴다.
    public boolean injectionSuspected() {
        return Boolean.FALSE.equals(suitable) && reason == ReviewReason.INJECTION;
    }
}
