package com.slop.orot.domain.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * [USER-003] 문제 풀이 내역 조회 조건. 페이지는 다른 목록과 같이 0부터 시작한다.
 *
 * @param type 실무(COMPANY)나 연습(PRACTICE)만 볼 때 보낸다. 보내지 않으면 둘 다 보여 준다.
 * @param page 페이지 번호, 보내지 않으면 0
 * @param size 페이지 크기, 보내지 않으면 20
 * */
public record SolutionHistoryRequest(
        SolutionType type,

        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 100, message = "페이지 크기는 100 이하여야 합니다.")
        Integer size
) {
}
