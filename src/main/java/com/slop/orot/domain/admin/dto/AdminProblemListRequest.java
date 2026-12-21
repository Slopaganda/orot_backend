package com.slop.orot.domain.admin.dto;

import com.slop.orot.domain.problem.entity.ProblemStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 관리자의 문제 목록 조회 조건. 모두 선택이며 페이지 번호는 1부터 시작한다.
 *
 * @param status  OPEN, CLOSED, CANCELED, HIDDEN 중 하나
 * @param keyword 문제 ID 또는 기업명의 일부. 앞에 #을 붙여도 된다
 * @param page    페이지 번호, 기본값 1
 * @param size    페이지 크기, 기본값 20
 */
public record AdminProblemListRequest(
        ProblemStatus status,

        @Size(max = 50, message = "검색어는 50자 이내로 입력해 주세요.")
        String keyword,

        @Min(value = 1, message = "페이지 번호는 1 이상이어야 합니다.")
        @Max(value = 100000, message = "페이지 번호가 너무 큽니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}