package com.slop.orot.domain.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.slop.orot.domain.evaluation.support.ReviewReason;

import java.util.List;

// tbl_evaluation.details에 저장하는 JSON. 평가했으면 항목 판정을, 1차 검토에서 걸렸으면 그 사유를 담는다.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EvaluationDetails(
        Review review,
        List<RequiredItem> required,
        List<DisqualifyingItem> disqualifying
) {
    public record Review(ReviewReason reason, String detail) {
    }

    public static EvaluationDetails ofItems(List<RequiredItem> required, List<DisqualifyingItem> disqualifying) {
        return new EvaluationDetails(null, required, disqualifying);
    }

    public static EvaluationDetails ofReview(ReviewReason reason, String detail) {
        return new EvaluationDetails(new Review(reason, detail), null, null);
    }
}
