package com.slop.orot.domain.auth.dto;

import com.slop.orot.global.validation.MaxBytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 메일의 링크로 받은 토큰과 새 비밀번호로 재설정하는 요청
 *
 * @param token              메일 링크에 담긴 재설정 토큰
 * @param newPassword        새 비밀번호 (가입과 같은 규칙)
 * @param newPasswordConfirm 새 비밀번호 확인
 * */
public record PasswordResetConfirmRequest(
        @NotBlank(message = "재설정 토큰은 필수입니다.")
        String token,

        @NotBlank(message = "새 비밀번호는 필수입니다.")
        @MaxBytes(value = 72, message = "비밀번호가 너무 깁니다. 영문·숫자·특수문자는 72자, 한글은 24자 이내로 입력해 주세요.")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,}$",
                message = "비밀번호는 영문과 숫자를 포함해 8자 이상이어야 합니다.")
        String newPassword,

        @NotBlank(message = "새 비밀번호 확인은 필수입니다.")
        String newPasswordConfirm
) { }
