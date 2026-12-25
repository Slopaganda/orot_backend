package com.slop.orot.domain.member.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 회원 탈퇴 요청
 *
 * @param password 본인 확인용 현재 비밀번호. 비밀번호가 있는 회원만 보낸다
 * @param code     본인 확인용 메일 인증번호. 소셜로만 가입해 비밀번호가 없는 회원만 보낸다
 * @param reason   탈퇴 사유(선택, 최대 200자)
 * */
public record WithdrawRequest(
        String password,

        @Pattern(regexp = "^[0-9]{6}$", message = "인증번호는 숫자 6자리여야 합니다.")
        String code,

        @Size(max = 200, message = "탈퇴 사유는 200자 이하로 입력해 주세요.")
        String reason
) {
}
