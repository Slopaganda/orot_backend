package com.slop.orot.domain.auth.dto;

/**
 * 소셜 로그인 결과. 둘 중 하나만 값이 있다.
 *
 * @param tokens      이미 연결된 회원이면 발급한 토큰
 * @param signupToken 연결된 회원이 없으면 가입을 이어 갈 때 쓰는 토큰
 */
public record SocialLoginResult(TokenResult tokens, String signupToken) {

    public static SocialLoginResult loggedIn(TokenResult tokens) {
        return new SocialLoginResult(tokens, null);
    }

    public static SocialLoginResult signupRequired(String signupToken) {
        return new SocialLoginResult(null, signupToken);
    }

    public boolean isLoggedIn() {
        return tokens != null;
    }
}
