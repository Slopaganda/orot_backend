package com.slop.orot.domain.admin.dto;

import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;

import java.time.LocalDateTime;

/**
 * 관리자에게 보여 주는 회원 정보(관리자 전용). 계정을 알아볼 수 있게 이메일을 담고, 닉네임은 담지 않는다.
 */
public record AdminMemberResponse(
        Long memberId,
        String email,
        Role role,
        MemberStatus status,
        LocalDateTime createdAt
) {
    /**
     * 회원 엔티티를 응답으로 바꾼다.
     *
     * @param member 회원
     * @return 응답
     */
    public static AdminMemberResponse from(Member member) {
        return new AdminMemberResponse(
                member.getMemberId(),
                member.getEmail(),
                member.getRole(),
                member.getStatus(),
                member.getCreatedAt());
    }
}