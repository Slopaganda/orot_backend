package com.slop.orot.domain.company.controller;

import com.slop.orot.domain.company.dto.CompanyProfileResponse;
import com.slop.orot.domain.company.dto.CompanyProfileUpdateRequest;
import com.slop.orot.domain.company.service.CompanyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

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

    /**
     * 내 기업 정보 저장 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  산업 분야, 기업 소개
     * @return 200, 저장한 뒤의 기업 정보와 인증 상태
     */
    @PutMapping("/me")
    public ResponseEntity<CompanyProfileResponse> updateMyProfile(@AuthenticationPrincipal Long memberId,
                                                                  @Valid @RequestBody CompanyProfileUpdateRequest request) {
        return ResponseEntity.ok(companyService.updateMyProfile(memberId, request));
    }

    /**
     * 내 기업 대표 이미지 등록·변경 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param file     multipart 이미지 (필드 이름 file)
     * @return 200, 바꾼 뒤의 기업 정보
     */
    @PutMapping(value = "/me/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CompanyProfileResponse> updateMyImage(
            @AuthenticationPrincipal Long memberId,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        return ResponseEntity.ok(companyService.updateMyImage(memberId, file));
    }

    /**
     * 내 기업 대표 이미지 삭제 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @return 204
     */
    @DeleteMapping("/me/image")
    public ResponseEntity<Void> deleteMyImage(@AuthenticationPrincipal Long memberId) {
        companyService.deleteMyImage(memberId);
        return ResponseEntity.noContent().build();
    }
}
