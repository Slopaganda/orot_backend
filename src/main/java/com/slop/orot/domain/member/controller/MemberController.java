package com.slop.orot.domain.member.controller;

import com.slop.orot.domain.auth.dto.EmailCodeResponse;
import com.slop.orot.domain.auth.support.RefreshTokenCookieFactory;
import com.slop.orot.domain.member.dto.PasswordChangeRequest;
import com.slop.orot.domain.member.dto.WithdrawRequest;
import com.slop.orot.domain.member.service.MemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;

    /**
     * 회원 탈퇴 API
     * 비밀번호(없으면 메일 인증번호)를 확인한 뒤 계정을 비활성화하고, 브라우저의 Refresh Token 쿠키도 지운다.
     *
     * @param memberId        로그인한 회원 ID (Access Token에서 꺼냄)
     * @param withdrawRequest 현재 비밀번호 또는 인증번호, 탈퇴 사유
     * @return 본문 없는 204 응답
     * */
    @DeleteMapping("/me")
    public ResponseEntity<Void> withdraw(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody WithdrawRequest withdrawRequest) {
        memberService.withdraw(memberId, withdrawRequest);

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.expire().toString())
                .build();
    }

    /**
     * 탈퇴 인증번호 발송 API
     * 비밀번호가 없는 회원이 탈퇴하기 전에, 가입한 이메일로 인증번호를 받는다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @return 인증번호 유효 시간(초)
     * */
    @PostMapping("/me/withdraw-codes")
    public ResponseEntity<EmailCodeResponse> sendWithdrawCode(@AuthenticationPrincipal Long memberId) {
        return ResponseEntity.ok(memberService.sendWithdrawCode(memberId));
    }

    /**
     * 비밀번호 변경 API
     * 현재 비밀번호를 확인한 뒤 바꾸고, 새 Refresh Token을 쿠키로 내려줘 로그인 상태를 유지한다.
     *
     * @param memberId              로그인한 회원 ID (Access Token에서 꺼냄)
     * @param passwordChangeRequest 현재 비밀번호와 새 비밀번호
     * @return 본문 없는 204 응답
     * */
    @PatchMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody PasswordChangeRequest passwordChangeRequest) {
        String newRefreshToken = memberService.changePassword(memberId, passwordChangeRequest);

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.create(newRefreshToken).toString())
                .build();
    }
}
