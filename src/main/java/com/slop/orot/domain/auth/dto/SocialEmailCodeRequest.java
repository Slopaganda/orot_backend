package com.slop.orot.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 모양이 비슷한 다른 나라 글자로 남의 계정에 연결하지 못하도록 ASCII 문자만 받는다
public record SocialEmailCodeRequest(
        @NotBlank(message = "이메일은 필수입니다.")
        @Pattern(regexp = SocialEmailCodeRequest.EMAIL_PATTERN, message = "이메일 형식이 올바르지 않습니다.")
        @Size(max = 100, message = "이메일은 100자 이하여야 합니다.")
        String email
) {
    public static final String EMAIL_PATTERN = "^[!-?A-~]+@[!-?A-~]+\\.[!-\\-/-?A-~]+$";
}
