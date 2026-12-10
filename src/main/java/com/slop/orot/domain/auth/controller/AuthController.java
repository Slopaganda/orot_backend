package com.slop.orot.domain.auth.controller;

import com.slop.orot.domain.auth.dto.CompanySignupRequest;
import com.slop.orot.domain.auth.dto.LoginRequest;
import com.slop.orot.domain.auth.dto.LoginResponse;
import com.slop.orot.domain.auth.dto.ReissueRequest;
import com.slop.orot.domain.auth.dto.UserSignupRequest;
import com.slop.orot.domain.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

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
     *
     * @param loginRequest 이메일, 비밀번호 담긴 로그인 요청
     * @return 발급된 Access Token이 담긴 로그인 응답
     * */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest loginRequest) {
        return ResponseEntity.ok(authService.login(loginRequest));
    }

    /**
     * Access Token 재발급 API
     *
     * @param reissueRequest Refresh Token이 담긴 재발급 요청
     * @return 새로 발급된 Access Token과 Refresh Token이 담긴 응답
     * */
    @PostMapping("/reissue")
    public ResponseEntity<LoginResponse> reissue(@Valid @RequestBody ReissueRequest reissueRequest) {
        return ResponseEntity.ok(authService.reissue(reissueRequest.refreshToken()));
    }

    /**
     * 로그아웃 API
     * 로그인한 회원의 Refresh Token을 삭제
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @return 본문 없는 204 응답
     * */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Long memberId) {
        authService.logout(memberId);

        return ResponseEntity.noContent().build();
    }
}
