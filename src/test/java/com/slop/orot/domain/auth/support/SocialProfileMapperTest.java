package com.slop.orot.domain.auth.support;

import com.slop.orot.domain.auth.dto.SocialProfile;
import com.slop.orot.domain.member.entity.SocialProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SocialProfileMapperTest {

    private final SocialProfileMapper mapper = new SocialProfileMapper();

    @Test
    @DisplayName("구글은 구글이 확인한 이메일만 믿는다")
    void google() {
        assertThat(mapper.map(SocialProvider.GOOGLE, Map.of("sub", "1", "email", "a@gmail.com", "email_verified", true)))
                .isEqualTo(new SocialProfile(SocialProvider.GOOGLE, "1", "a@gmail.com", true));
        assertThat(mapper.map(SocialProvider.GOOGLE, Map.of("sub", "1", "email", "a@gmail.com", "email_verified", false))
                .emailTrusted()).isFalse();
    }

    @Test
    @DisplayName("깃허브는 숫자 ID를 문자로 바꾸고, 공개 프로필의 이메일은 쓰지 않는다")
    void github() {
        assertThat(mapper.map(SocialProvider.GITHUB, Map.of("id", 55, "email", "public@x.com",
                SocialUserService.GITHUB_EMAIL, "real@x.com")))
                .isEqualTo(new SocialProfile(SocialProvider.GITHUB, "55", "real@x.com", true));
        assertThat(mapper.map(SocialProvider.GITHUB, Map.of("id", 55, "email", "public@x.com")))
                .isEqualTo(new SocialProfile(SocialProvider.GITHUB, "55", null, false));
    }

    @Test
    @DisplayName("카카오는 이메일이 없거나 만료됐으면 받지 않은 것으로 보고, 카카오가 인증한 이메일만 믿는다")
    void kakao() {
        assertThat(mapper.map(SocialProvider.KAKAO, Map.of("id", 12345678901L)))
                .isEqualTo(new SocialProfile(SocialProvider.KAKAO, "12345678901", null, false));
        assertThat(mapper.map(SocialProvider.KAKAO, Map.of("id", 1, "kakao_account",
                Map.of("email", "a@kakao.com", "is_email_valid", true, "is_email_verified", true))))
                .isEqualTo(new SocialProfile(SocialProvider.KAKAO, "1", "a@kakao.com", true));
        assertThat(mapper.map(SocialProvider.KAKAO, Map.of("id", 1, "kakao_account",
                Map.of("email", "a@kakao.com", "is_email_valid", true, "is_email_verified", false))))
                .isEqualTo(new SocialProfile(SocialProvider.KAKAO, "1", "a@kakao.com", false));
        assertThat(mapper.map(SocialProvider.KAKAO, Map.of("id", 1, "kakao_account",
                Map.of("email", "a@kakao.com", "is_email_valid", false, "is_email_verified", true))))
                .isEqualTo(new SocialProfile(SocialProvider.KAKAO, "1", null, false));
    }

    @Test
    @DisplayName("네이버 이메일은 확인되지 않은 것으로 본다")
    void naver() {
        assertThat(mapper.map(SocialProvider.NAVER,
                Map.of("response", Map.of("id", "abc", "email", "a@naver.com"))))
                .isEqualTo(new SocialProfile(SocialProvider.NAVER, "abc", "a@naver.com", false));
    }

    @Test
    @DisplayName("ASCII가 아닌 글자가 섞인 이메일은 받지 않은 것으로 본다")
    void nonAsciiEmail() {
        SocialProfile profile = mapper.map(SocialProvider.GOOGLE,
                Map.of("sub", "1", "email", "m\u0131ke@gmail.com", "email_verified", true));

        assertThat(profile.email()).isNull();
        assertThat(profile.emailTrusted()).isFalse();
    }

    @Test
    @DisplayName("소셜 회원 ID가 없으면 진행하지 않는다")
    void missingId() {
        assertThatThrownBy(() -> mapper.map(SocialProvider.NAVER, Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
