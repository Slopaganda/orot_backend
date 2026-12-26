package com.slop.orot.domain.auth.dto;

import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.entity.SocialProvider;

import java.util.List;

/**
 * 이미 가입한 회원이 쓸 수 있는 로그인 방법
 *
 * @param role        회원 유형. 유형마다 로그인 화면이 다르다
 * @param hasPassword 이메일과 비밀번호로 로그인할 수 있는지 여부
 * @param providers   연결된 소셜 서비스
 */
public record JoinedAccountResponse(Role role, boolean hasPassword, List<SocialProvider> providers) {
}
