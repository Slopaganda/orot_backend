package com.slop.orot.domain.auth.dto;

import com.slop.orot.domain.member.entity.SocialProvider;

/**
 * 소셜 서비스가 알려 준 사용자 정보
 *
 * @param provider       소셜 서비스
 * @param providerUserId 소셜 서비스가 준 고유 회원 ID
 * @param email          이메일. 받지 못했으면 null
 * @param emailTrusted   소셜 서비스가 본인 이메일임을 확인했는지 여부
 */
public record SocialProfile(SocialProvider provider, String providerUserId, String email, boolean emailTrusted) {
}
