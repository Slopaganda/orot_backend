package com.slop.orot.domain.answerreview.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/**
 * [MATCH-001] 답안 검토 목록 조회 조건. 모두 선택이다.
 * 상태 필터를 보내지 않으면 ALL, 정렬을 보내지 않으면 new(최근 마감순)다. 페이지 번호는 0부터 시작한다.
 */
public record AnswerReviewListRequest(
        ReviewFilter review,

        @Pattern(regexp = "new|old|pass|left", message = "정렬은 new, old, pass, left 중 하나여야 합니다.")
        String sort,

        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}
