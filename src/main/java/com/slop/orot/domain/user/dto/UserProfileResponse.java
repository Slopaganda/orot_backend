package com.slop.orot.domain.user.dto;

import com.slop.orot.domain.user.entity.User;

/**
 * 참여자 본인에게만 내려주는 프로필 응답.
 * 이메일·닉네임이 들어 있으므로 기업 응답에는 쓰지 않는다.
 * */
public record UserProfileResponse(
        String email,
        String nickname
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(user.getMember().getEmail(), user.getNickname());
    }
}
