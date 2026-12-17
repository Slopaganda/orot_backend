package com.slop.orot.domain.auth.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RefreshTokenCookieFactory {

    public static final String COOKIE_NAME = "refresh_token";
    private static final String COOKIE_PATH = "/api/auth";

    private final Duration maxAge;
    private final boolean secure;

    public RefreshTokenCookieFactory(
            @Value("${jwt.refresh-expiration-ms}") long refreshExpirationMs,
            @Value("${auth.cookie.secure}") boolean secure
            ) {
        this.maxAge = Duration.ofMillis(refreshExpirationMs);
        this.secure = secure;
    }

    /**
     * Refresh Token을 담은 쿠키 생성
     *
     * @param refreshToken 쿠키에 담을 Refresh Token
     * @return 토큰과 만료 시간이 같은 쿠키
     * */
    public ResponseCookie create(String refreshToken) {
        return build(refreshToken, maxAge);
    }

    /**
     * 로그아웃용 쿠키 생성
     * 수명이 0인 같은 이름의 쿠키를 보내 브라우저가 기존 쿠키를 지우게 한다.
     *
     * @return 즉시 만료되는 빈 쿠키
     * */
    public ResponseCookie expire() {
        return build("", Duration.ZERO);
    }

    private ResponseCookie build(String value, Duration age) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(age)
                .build();
    }
}
