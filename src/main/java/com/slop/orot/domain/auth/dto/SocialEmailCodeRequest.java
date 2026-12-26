package com.slop.orot.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 모양이 비슷한 다른 나라 글자로 남의 이메일인 것처럼 가입하지 못하도록 ASCII 문자만 받는다
public record SocialEmailCodeRequest(
        @NotBlank(message = "이메일은 필수입니다.")
        @Pattern(regexp = SocialEmailCodeRequest.EMAIL_PATTERN, message = "이메일 형식이 올바르지 않습니다.")
        @Size(max = 100, message = "이메일은 100자 이하여야 합니다.")
        String email
) {
    private static final String LOCAL_PART = "[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+";
    private static final String DOMAIN_LABEL = "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?";

    // 점으로 나눈 칸이 비어 있거나 도메인에 쓸 수 없는 문자가 있으면 받지 않는다. 너무 긴 값은 먼저 거른다
    public static final String EMAIL_PATTERN = "^(?=.{1,254}$)"
            + LOCAL_PART + "(?:\\." + LOCAL_PART + ")*"
            + "@" + DOMAIN_LABEL + "(?:\\." + DOMAIN_LABEL + ")+$";
}
