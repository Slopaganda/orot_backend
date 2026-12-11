package com.slop.orot.domain.submission.controller;

import com.slop.orot.domain.submission.dto.PrivacyCheckRequest;
import com.slop.orot.domain.submission.dto.PrivacyCheckResponse;
import com.slop.orot.domain.submission.service.SubmissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/privacy-checks")
@RequiredArgsConstructor
public class PrivacyCheckController {

    private final SubmissionService submissionService;

    /**
     * [API-SUB-04] 개인정보 검토 API
     * 저장하지 않고 검사 결과만 돌려준다. 검출되면 safe=false와 마스킹한 위치 목록을 준다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param privacyCheckRequest 본문과 AI 사용 내역
     * @return 200, 안전 여부와 검출 목록
     */
    @PostMapping
    public ResponseEntity<PrivacyCheckResponse> check(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody PrivacyCheckRequest privacyCheckRequest) {
        return ResponseEntity.ok(submissionService.checkPrivacy(memberId, privacyCheckRequest));
    }
}
