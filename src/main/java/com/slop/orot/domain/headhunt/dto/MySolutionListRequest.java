package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.SolutionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 기업에 보여 줄 내 풀이 목록 조회 조건. 모두 선택이고, solutionType을 비우면 연습과 실무를 모두 준다.
 */
public record MySolutionListRequest(
        SolutionType solutionType,

        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        @Max(value = 1_000_000, message = "페이지 번호가 너무 큽니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}
