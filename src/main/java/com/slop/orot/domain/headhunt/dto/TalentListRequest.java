package com.slop.orot.domain.headhunt.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 인재 목록 조회 조건. 모두 선택이고, sort를 비우면 최근에 통과한 순서다.
 */
public record TalentListRequest(
        Long fieldId,

        @Size(max = 20, message = "닉네임은 20자 이하여야 합니다.")
        String nickname,

        TalentSort sort,

        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        @Max(value = 1_000_000, message = "페이지 번호가 너무 큽니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}
