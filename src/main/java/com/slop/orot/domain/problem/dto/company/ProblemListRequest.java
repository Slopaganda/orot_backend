package com.slop.orot.domain.problem.dto.company;

import com.slop.orot.domain.problem.entity.ProblemStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 기업의 출제 문제 목록 조회 조건.
 * 상태는 필수이며 DRAFT, OPEN, CLOSED 중 하나만 고를 수 있다. 전체 조회는 없다.
 * 검색어(제목에 포함), 분야(이름 하나)는 선택이며 보내지 않으면 거르지 않는다.
 * 페이지 번호는 0부터 시작하고, 페이지 번호와 크기는 선택이다.
 */
public record ProblemListRequest(
        @NotNull(message = "상태는 필수입니다.")
        ProblemStatus status,

        @Size(max = 50, message = "검색어는 50자 이하여야 합니다.")
        String keyword,

        @Size(max = 20, message = "분야 이름은 20자 이하여야 합니다.")
        String field,

        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}
