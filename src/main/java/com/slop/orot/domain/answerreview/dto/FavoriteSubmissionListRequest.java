package com.slop.orot.domain.answerreview.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 관심 풀이 모아 보기 조회 조건. 모두 선택이다. 페이지 번호는 0부터 시작한다.
 */
public record FavoriteSubmissionListRequest(
        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}
