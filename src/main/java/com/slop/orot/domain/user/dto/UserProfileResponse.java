package com.slop.orot.domain.user.dto;

import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.user.entity.User;

import java.time.LocalDateTime;

/**
 * 참여자 본인에게만 내려주는 프로필 응답.
 * 이메일·닉네임이 들어 있으므로 기업 응답에는 쓰지 않는다.
 * createdAt은 가입 일시, updatedAt은 계정 정보를 마지막으로 바꾼 시각이다. 가입 직후에는 둘이 같다.
 * */
public record UserProfileResponse(
        String email,
        String nickname,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static UserProfileResponse from(User user) {
        Member member = user.getMember();
        return new UserProfileResponse(member.getEmail(), user.getNickname(),
                member.getCreatedAt(), member.getUpdatedAt());
    }
}
