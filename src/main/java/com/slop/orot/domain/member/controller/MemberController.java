package com.slop.orot.domain.member.controller;

import com.slop.orot.domain.auth.support.RefreshTokenCookieFactory;
import com.slop.orot.domain.member.dto.WithdrawRequest;
import com.slop.orot.domain.member.service.MemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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
     * 비밀번호를 다시 확인한 뒤 계정을 비활성화하고, 브라우저의 Refresh Token 쿠키도 지운다.
     *
     * @param memberId        로그인한 회원 ID (Access Token에서 꺼냄)
     * @param withdrawRequest 현재 비밀번호와 탈퇴 사유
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
}
