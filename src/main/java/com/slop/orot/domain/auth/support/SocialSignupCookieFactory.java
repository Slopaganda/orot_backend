package com.slop.orot.domain.auth.support;

import com.slop.orot.domain.auth.repository.SocialSignupRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

// 소셜 로그인을 한 브라우저만 가입을 이어 갈 수 있도록 토큰을 HttpOnly 쿠키로 준다
@Component
public class SocialSignupCookieFactory {

    public static final String COOKIE_NAME = "social_signup";
    private static final String COOKIE_PATH = "/api/auth/social";

    private final boolean secure;

    public SocialSignupCookieFactory(@Value("${auth.cookie.secure}") boolean secure) {
        this.secure = secure;
    }

    public ResponseCookie create(String signupToken) {
        return build(signupToken, SocialSignupRepository.TTL);
    }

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
