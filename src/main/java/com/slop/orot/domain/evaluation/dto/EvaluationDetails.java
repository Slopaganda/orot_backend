package com.slop.orot.domain.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.slop.orot.domain.evaluation.support.ReviewReason;

import java.util.List;

// tbl_evaluation.details에 저장하는 JSON. 평가했으면 항목 판정을, 검토에서 걸렸거나 인젝션이 의심되면 그 사유를 담는다.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EvaluationDetails(
        Review review,
        List<RequiredItem> required,
        List<DisqualifyingItem> disqualifying
) {
    public record Review(ReviewReason reason, String detail) {
    }

    // review는 인젝션 의심처럼 기록만 하고 평가를 이어 간 경우에만 넣는다.
    public static EvaluationDetails ofItems(Review review, List<RequiredItem> required,
                                            List<DisqualifyingItem> disqualifying) {
        return new EvaluationDetails(review, required, disqualifying);
    }

    public static EvaluationDetails ofReview(ReviewReason reason, String detail) {
        return new EvaluationDetails(new Review(reason, detail), null, null);
    }
}
