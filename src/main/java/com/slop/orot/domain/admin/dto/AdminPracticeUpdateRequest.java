package com.slop.orot.domain.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminPracticeUpdateRequest(
        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = 200, message = "제목은 200자 이내로 입력해 주세요.")
        String title,

        @NotBlank(message = "문제 상황을 입력해 주세요.")
        @Size(max = 4000, message = "문제 상황은 4000자 이내로 입력해 주세요.")
        String situation,

        @NotBlank(message = "요구사항을 입력해 주세요.")
        @Size(max = 4000, message = "요구사항은 4000자 이내로 입력해 주세요.")
        String requirement,

        @NotNull(message = "공개 여부를 선택해 주세요.")
        Boolean publish
) {

    public AdminPracticeUpdateRequest {
        title = clean(title);
        situation = clean(situation);
        requirement = clean(requirement);
    }

    /**
     * NUL 문자(PostgreSQL에 저장 불가)를 없애고 전각 공백까지 앞뒤 공백을 지운다.
     *
     * @param value 다듬을 값
     * @return 다듬은 값. null이면 null
     */
    private static String clean(String value) {
        return value == null ? null : value.replace("\u0000", "").strip();
    }
}