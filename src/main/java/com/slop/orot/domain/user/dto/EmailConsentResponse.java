package com.slop.orot.domain.user.dto;

import com.slop.orot.domain.user.entity.User;

import java.time.LocalDateTime;

/**
 * [USER-004] 이메일 제공 동의 상태 응답.
 *
 * @param agreed   기업에 이메일을 제공하는 데 동의했는지
 * @param agreedAt 동의한 시각 (동의하지 않았으면 null)
 * */
public record EmailConsentResponse(
        boolean agreed,
        LocalDateTime agreedAt
) {
    public static EmailConsentResponse from(User user) {
        return new EmailConsentResponse(user.isAgreed(), user.getAgreedAt());
    }
}
