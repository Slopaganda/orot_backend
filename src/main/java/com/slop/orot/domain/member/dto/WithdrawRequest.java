package com.slop.orot.domain.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 회원 탈퇴 요청
 *
 * @param password 본인 확인용 현재 비밀번호
 * @param reason   탈퇴 사유(선택, 최대 200자)
 * */
public record WithdrawRequest(
        @NotBlank(message = "비밀번호는 필수입니다.")
        String password,

        @Size(max = 200, message = "탈퇴 사유는 200자 이하로 입력해 주세요.")
        String reason
) {
}
