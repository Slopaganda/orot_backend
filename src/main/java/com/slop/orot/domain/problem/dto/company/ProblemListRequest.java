package com.slop.orot.domain.problem.dto.company;

import com.slop.orot.domain.problem.entity.ProblemStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 기업의 출제 문제 목록 조회 조건. 모두 선택이다.
 * 상태는 DRAFT, OPEN, CLOSED만 고를 수 있고, 보내지 않으면 이 셋 모두를 돌려준다. 페이지 번호는 0부터 시작한다.
 */
public record ProblemListRequest(
        ProblemStatus status,

        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}
