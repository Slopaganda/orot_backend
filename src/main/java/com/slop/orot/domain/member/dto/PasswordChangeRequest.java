package com.slop.orot.domain.member.dto;

import com.slop.orot.global.validation.MaxBytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 로그인 상태에서 비밀번호를 바꾸는 요청
 *
 * @param currentPassword 본인 확인용 현재 비밀번호
 * @param newPassword     새 비밀번호 (가입과 같은 규칙)
 *
 * */
public record PasswordChangeRequest(
        @NotBlank(message = "현재 비밀번호는 필수입니다.")
        String currentPassword,

        @NotBlank(message = "새 비밀번호는 필수입니다.")
        @MaxBytes(value = 72, message = "비밀번호가 너무 깁니다. 영문·숫자·특수문자는 72자, 한글은 24자 이내로 입력해 주세요.")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,}$", message = "비밀번호는 영문과 숫자를 포함해 8자 이상이어야 합니다.")
        String newPassword
) {
}
