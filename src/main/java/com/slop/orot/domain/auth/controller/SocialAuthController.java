package com.slop.orot.domain.auth.controller;

import com.slop.orot.domain.auth.dto.EmailCodeResponse;
import com.slop.orot.domain.auth.dto.LoginResponse;
import com.slop.orot.domain.auth.dto.SocialEmailCodeRequest;
import com.slop.orot.domain.auth.dto.SocialEmailVerifyRequest;
import com.slop.orot.domain.auth.dto.SocialSignupRequest;
import com.slop.orot.domain.auth.dto.SocialSignupResponse;
import com.slop.orot.domain.auth.dto.TokenResult;
import com.slop.orot.domain.auth.service.SocialLoginService;
import com.slop.orot.domain.auth.support.RefreshTokenCookieFactory;
import com.slop.orot.domain.auth.support.SocialSignupCookieFactory;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * [AUTH-008] 소셜 로그인 뒤 가입·연결 API
 * 로그인 시작(/api/auth/oauth2/authorize/{provider})과 콜백은 Spring Security가 처리한다.
 */
@RestController
@RequestMapping("/api/auth/social")
@RequiredArgsConstructor
public class SocialAuthController {

    private final SocialLoginService socialLoginService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;
    private final SocialSignupCookieFactory socialSignupCookieFactory;

    /**
     * 진행 중인 소셜 가입 조회 API
     *
     * @param signupToken 쿠키에 담긴 가입용 토큰
     * @return 소셜 서비스, 이메일, 다음 단계
     */
    @GetMapping("/signup")
    public ResponseEntity<SocialSignupResponse> getPending(
            @CookieValue(name = SocialSignupCookieFactory.COOKIE_NAME, required = false) String signupToken) {
        return ResponseEntity.ok(socialLoginService.getPending(signupToken));
    }

    /**
     * 소셜 가입용 인증번호 발송 API
     *
     * @param signupToken 쿠키에 담긴 가입용 토큰
     * @param request     인증번호를 받을 이메일
     * @return 인증번호 유효 시간(초)
     */
    @PostMapping("/email/verification-codes")
    public ResponseEntity<EmailCodeResponse> sendEmailCode(
            @CookieValue(name = SocialSignupCookieFactory.COOKIE_NAME, required = false) String signupToken,
            @Valid @RequestBody SocialEmailCodeRequest request) {
        return ResponseEntity.ok(socialLoginService.sendEmailCode(signupToken, request.email()));
    }

    /**
     * 소셜 가입용 인증번호 확인 API
     *
     * @param signupToken 쿠키에 담긴 가입용 토큰
     * @param request     이메일과 6자리 인증번호
     * @return 소셜 서비스, 이메일, 다음 단계
     */
    @PostMapping("/email/verify")
    public ResponseEntity<SocialSignupResponse> verifyEmail(
            @CookieValue(name = SocialSignupCookieFactory.COOKIE_NAME, required = false) String signupToken,
            @Valid @RequestBody SocialEmailVerifyRequest request) {
        return ResponseEntity.ok(socialLoginService.verifyEmail(signupToken, request.email(), request.code()));
    }

    /**
     * 소셜 회원가입 API. 가입하면 바로 로그인된다.
     *
     * @param signupToken 쿠키에 담긴 가입용 토큰
     * @param request     닉네임
     * @return Access Token과 역할
     */
    @PostMapping("/signup")
    public ResponseEntity<LoginResponse> signup(
            @CookieValue(name = SocialSignupCookieFactory.COOKIE_NAME, required = false) String signupToken,
            @Valid @RequestBody SocialSignupRequest request) {
        return toTokenResponse(HttpStatus.CREATED, socialLoginService.signup(signupToken, request.nickname()));
    }

    /**
     * 기존 회원에 소셜 계정 연결 API. 연결하면 바로 로그인된다.
     *
     * @param signupToken 쿠키에 담긴 가입용 토큰
     * @return Access Token과 역할
     */
    @PostMapping("/link")
    public ResponseEntity<LoginResponse> link(
            @CookieValue(name = SocialSignupCookieFactory.COOKIE_NAME, required = false) String signupToken) {
        return toTokenResponse(HttpStatus.OK, socialLoginService.link(signupToken));
    }

    private ResponseEntity<LoginResponse> toTokenResponse(HttpStatus status, TokenResult tokenResult) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE,
                        refreshTokenCookieFactory.create(tokenResult.refreshToken()).toString(),
                        socialSignupCookieFactory.expire().toString())
                .body(new LoginResponse(tokenResult.accessToken(), tokenResult.role()));
    }
}
