package com.slop.orot.domain.member.entity;

import java.util.Locale;

public enum SocialProvider {
    GOOGLE, KAKAO, NAVER, GITHUB;

    // Spring Security 설정의 이름(google, kakao 등)을 바꾼다
    public static SocialProvider from(String registrationId) {
        return valueOf(registrationId.toUpperCase(Locale.ROOT));
    }
}
