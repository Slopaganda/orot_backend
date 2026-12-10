package com.slop.orot.domain.auth.controller;

import com.slop.orot.domain.auth.dto.*;
import com.slop.orot.domain.auth.service.AuthService;
import com.slop.orot.domain.auth.support.RefreshTokenCookieFactory;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;

    /**
     * 개인 회원가입 API
     *
     * @param userSignupRequest 이메일, 비밀번호, 닉네임이 담긴 가입 요청
     * @return 생성된 회원의 memberId
     * */
    @PostMapping("/signup/user")
    public ResponseEntity<Long> signupUser(@Valid @RequestBody UserSignupRequest userSignupRequest) {
        Long userId = authService.signupUser(userSignupRequest);

        return ResponseEntity.status(HttpStatus.CREATED).body(userId);
    }

    /**
     * 기업 회원가입 API
     *
     * @param companySignupRequest 이메일, 비밀번호, 회사 정보가 담긴 가입 요청
     * @return 생성된 회원의 memberId
     * */
    @PostMapping("/signup/company")
    public ResponseEntity<Long> signupCompany(@Valid @RequestBody CompanySignupRequest companySignupRequest) {
        Long companyId = authService.signupCompany(companySignupRequest);

        return ResponseEntity.status(HttpStatus.CREATED).body(companyId);
    }

    /**
     * 로그인 API
     * Refresh Token은 본문 대신 HttpOnly 쿠키로 전달
     *
     * @param loginRequest 이메일, 비밀번호 담긴 로그인 요청
     * @return 발급된 Access Token이 담긴 로그인 응답
     * */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest loginRequest) {
        return toTokenResponse(authService.login(loginRequest));
    }

    /**
     * Access Token 재발급 API
     * 쿠키가 없으면 null이 전달되며, 서비스의 토큰 검증에서 401로 거절된다.
     *
     * @param refreshToken 쿠키에 담긴 Refresh Token
     * @return 새 Access Token과 역할이 담긴 응답
     * */
    @PostMapping("/reissue")
    public ResponseEntity<LoginResponse> reissue(
            @CookieValue(name = RefreshTokenCookieFactory.COOKIE_NAME, required = false) String refreshToken) {
        return toTokenResponse(authService.reissue(refreshToken));
    }

    /**
     * 로그아웃 API
     * 로그인한 회원의 Refresh Token을 Redis와 브라우저 쿠키에서 삭제
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @return 본문 없는 204 응답
     * */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Long memberId) {
        authService.logout(memberId);

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.expire().toString())
                .build();
    }

    private ResponseEntity<LoginResponse> toTokenResponse(TokenResult tokenResult) {
        ResponseCookie cookie = refreshTokenCookieFactory.create(tokenResult.refreshToken());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(new LoginResponse(tokenResult.accessToken(), tokenResult.role()));
    }
}
