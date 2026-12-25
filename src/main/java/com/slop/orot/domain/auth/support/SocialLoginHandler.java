package com.slop.orot.domain.auth.support;

import com.slop.orot.domain.auth.dto.SocialLoginResult;
import com.slop.orot.domain.auth.dto.SocialProfile;
import com.slop.orot.domain.auth.service.SocialLoginService;
import com.slop.orot.domain.member.entity.SocialProvider;
import com.slop.orot.global.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * [AUTH-008] 소셜 로그인이 끝나면 쿠키를 주고 프론트 화면으로 돌려보낸다.
 * - 연결된 회원: refresh_token 쿠키를 주고 메인으로. 프론트가 재발급 API로 Access Token을 받는다
 * - 처음 온 사람: social_signup 쿠키를 주고 소셜 가입 화면으로
 * - 실패: 로그인 화면으로. 이유는 socialError에 담는다
 */
@Slf4j
@Component
public class SocialLoginHandler implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    private static final String LOGIN_FAILED = "SOCIAL_LOGIN_FAILED";

    private final SocialLoginService socialLoginService;
    private final SocialProfileMapper socialProfileMapper;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;
    private final SocialSignupCookieFactory socialSignupCookieFactory;
    private final String frontendBaseUrl;

    public SocialLoginHandler(SocialLoginService socialLoginService,
                              SocialProfileMapper socialProfileMapper,
                              RefreshTokenCookieFactory refreshTokenCookieFactory,
                              SocialSignupCookieFactory socialSignupCookieFactory,
                              @Value("${social-login.frontend-base-url}") String frontendBaseUrl) {
        this.socialLoginService = socialLoginService;
        this.socialProfileMapper = socialProfileMapper;
        this.refreshTokenCookieFactory = refreshTokenCookieFactory;
        this.socialSignupCookieFactory = socialSignupCookieFactory;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        closeSession(request);

        try {
            OAuth2AuthenticationToken token = (OAuth2AuthenticationToken) authentication;
            SocialProfile profile = socialProfileMapper.map(
                    SocialProvider.from(token.getAuthorizedClientRegistrationId()),
                    token.getPrincipal().getAttributes());
            SocialLoginResult result = socialLoginService.login(profile);

            if (result.isLoggedIn()) {
                addCookie(response, refreshTokenCookieFactory.create(result.tokens().refreshToken()));
                response.sendRedirect(frontendBaseUrl + "/");
            } else {
                addCookie(response, socialSignupCookieFactory.create(result.signupToken()));
                response.sendRedirect(frontendBaseUrl + "/signup/social");
            }
        } catch (BusinessException e) {
            redirectToLogin(response, e.getErrorCode().name());
        } catch (RuntimeException e) {
            // 예외 메시지에 개인정보가 들어 있을 수 있어 종류만 남긴다
            log.error("소셜 로그인 처리 실패: {}", e.getClass().getSimpleName());
            redirectToLogin(response, LOGIN_FAILED);
        }
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        closeSession(request);
        log.warn("소셜 로그인 인증 실패: {}", exception.getClass().getSimpleName());
        redirectToLogin(response, LOGIN_FAILED);
    }

    // 세션은 소셜 서비스에 다녀오는 동안만 쓴다. 로그인 상태는 지금처럼 토큰으로만 확인한다
    private void closeSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }
    }

    private void addCookie(HttpServletResponse response, ResponseCookie cookie) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void redirectToLogin(HttpServletResponse response, String errorCode) throws IOException {
        response.sendRedirect(frontendBaseUrl + "/login?socialError=" + errorCode);
    }
}
