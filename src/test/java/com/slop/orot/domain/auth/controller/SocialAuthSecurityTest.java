package com.slop.orot.domain.auth.controller;

import com.slop.orot.domain.auth.dto.SocialSignupResponse;
import com.slop.orot.domain.auth.dto.SocialSignupStep;
import com.slop.orot.domain.auth.dto.TokenResult;
import com.slop.orot.domain.auth.service.SocialLoginService;
import com.slop.orot.domain.auth.support.RefreshTokenCookieFactory;
import com.slop.orot.domain.auth.support.SocialLoginHandler;
import com.slop.orot.domain.auth.support.SocialProfileMapper;
import com.slop.orot.domain.auth.support.SocialSignupCookieFactory;
import com.slop.orot.domain.auth.support.SocialUserService;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.entity.SocialProvider;
import com.slop.orot.global.config.SecurityConfig;
import com.slop.orot.global.exception.GlobalExceptionHandler;
import com.slop.orot.global.exception.SecurityExceptionHandler;
import com.slop.orot.global.jwt.JwtAuthenticationFilter;
import com.slop.orot.global.jwt.JwtProvider;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SocialAuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, SecurityExceptionHandler.class,
        GlobalExceptionHandler.class, SocialLoginHandler.class, SocialProfileMapper.class,
        RefreshTokenCookieFactory.class, SocialSignupCookieFactory.class})
@TestPropertySource(properties = {
        "social-login.backend-base-url=https://www.blindorot.xyz",
        "social-login.frontend-base-url=https://www.blindorot.xyz"
})
class SocialAuthSecurityTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private SocialLoginService socialLoginService;
    @MockitoBean private SocialUserService socialUserService;
    @MockitoBean private JwtProvider jwtProvider;

    @ParameterizedTest
    @CsvSource({
            "google, https://accounts.google.com/",
            "github, https://github.com/login/oauth/authorize",
            "kakao, https://kauth.kakao.com/oauth/authorize",
            "naver, https://nid.naver.com/oauth2.0/authorize"
    })
    @DisplayName("로그인을 시작하면 콘솔에 등록한 콜백 주소와 state를 담아 소셜 서비스로 보낸다")
    void authorize(String provider, String authorizationUri) throws Exception {
        String location = mockMvc.perform(get("/api/auth/oauth2/authorize/" + provider))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();

        assertThat(location).startsWith(authorizationUri).contains("state=");
        assertThat(URLDecoder.decode(location, StandardCharsets.UTF_8))
                .contains("redirect_uri=https://www.blindorot.xyz/api/auth/oauth2/callback/" + provider);
    }

    @Test
    @DisplayName("우리가 시작하지 않은 로그인의 콜백은 거절하고 로그인 화면으로 보낸다")
    void callback_unknownState() throws Exception {
        mockMvc.perform(get("/api/auth/oauth2/callback/google").param("code", "code").param("state", "forged"))
                .andExpect(redirectedUrl("https://www.blindorot.xyz/login?socialError=SOCIAL_LOGIN_FAILED"));
        verifyNoInteractions(socialLoginService);
    }

    @Test
    @DisplayName("가입용 쿠키로 진행 중인 소셜 가입을 조회한다")
    void getPending() throws Exception {
        given(socialLoginService.getPending("token")).willReturn(
                new SocialSignupResponse(SocialProvider.NAVER, "a@naver.com", SocialSignupStep.VERIFY_EMAIL, null));

        mockMvc.perform(get("/api/auth/social/signup").cookie(new Cookie("social_signup", "token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("NAVER"))
                .andExpect(jsonPath("$.email").value("a@naver.com"))
                .andExpect(jsonPath("$.nextStep").value("VERIFY_EMAIL"));
    }

    @Test
    @DisplayName("가입하면 로그인 쿠키를 주고 가입용 쿠키는 지운다")
    void signup() throws Exception {
        given(socialLoginService.signup("token", "오롯이")).willReturn(new TokenResult("access", "refresh", Role.USER));

        mockMvc.perform(post("/api/auth/social/signup").cookie(new Cookie("social_signup", "token"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"오롯이\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").value("access"))
                .andExpect(cookie().value("refresh_token", "refresh"))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().maxAge("social_signup", 0));
    }

    @Test
    @DisplayName("ASCII가 아닌 글자가 섞인 이메일로는 인증번호를 보내지 않는다")
    void sendEmailCode_nonAscii() throws Exception {
        mockMvc.perform(post("/api/auth/social/email/verification-codes").cookie(new Cookie("social_signup", "token"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"m\u0131ke@gmail.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verifyNoInteractions(socialLoginService);
    }
}
