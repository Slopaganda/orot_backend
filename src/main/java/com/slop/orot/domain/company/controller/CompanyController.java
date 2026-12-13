package com.slop.orot.domain.company.controller;

import com.slop.orot.domain.company.dto.CompanyProfileResponse;
import com.slop.orot.domain.company.service.CompanyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/companies")
@RequiredArgsConstructor
public class CompanyController {

    private final CompanyService companyService;

    /**
     * 내 기업 정보 조회 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @return 200, 기업 정보와 인증 상태
     */
    @GetMapping("/me")
    public ResponseEntity<CompanyProfileResponse> getMyProfile(@AuthenticationPrincipal Long memberId) {
        return ResponseEntity.ok(companyService.getMyProfile(memberId));
    }
}
