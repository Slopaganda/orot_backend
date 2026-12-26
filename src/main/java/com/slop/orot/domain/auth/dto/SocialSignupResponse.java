package com.slop.orot.domain.auth.dto;

import com.slop.orot.domain.member.entity.SocialProvider;

/**
 * @param provider 로그인한 소셜 서비스
 * @param email    소셜 서비스가 알려 줬거나 인증한 이메일. 모르면 null
 * @param nextStep 다음에 보여 줄 화면
 * @param joined   같은 이메일로 이미 가입한 회원의 로그인 방법. nextStep이 ALREADY_JOINED일 때만 있고, 아니면 null
 */
public record SocialSignupResponse(
        SocialProvider provider,
        String email,
        SocialSignupStep nextStep,
        JoinedAccountResponse joined
) {
}
