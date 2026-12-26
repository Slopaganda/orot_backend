package com.slop.orot.domain.auth.dto;

import com.slop.orot.domain.member.entity.SocialProvider;

/**
 * 소셜 로그인은 했지만 아직 회원과 연결되지 않은 상태. Redis에 잠시 저장한다.
 *
 * @param emailTrusted  소셜 서비스가 본인 이메일임을 확인했는지 여부
 * @param emailVerified 우리가 보낸 인증번호로 이메일을 확인했는지 여부
 */
public record PendingSocialSignup(
        SocialProvider provider,
        String providerUserId,
        String email,
        boolean emailTrusted,
        boolean emailVerified
) {
    public static PendingSocialSignup from(SocialProfile profile) {
        return new PendingSocialSignup(profile.provider(), profile.providerUserId(),
                profile.email(), profile.emailTrusted(), false);
    }

    // 소셜 서비스나 인증번호로 본인 이메일임을 확인했는지 여부
    public boolean hasConfirmedEmail() {
        return emailTrusted || emailVerified;
    }

    public PendingSocialSignup verified(String verifiedEmail) {
        return new PendingSocialSignup(provider, providerUserId, verifiedEmail, emailTrusted, true);
    }
}
