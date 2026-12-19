package com.slop.orot.domain.admin.controller;

import com.slop.orot.domain.admin.dto.AdminCompanyResponse;
import com.slop.orot.domain.admin.dto.CompanyVerificationRequest;
import com.slop.orot.domain.admin.service.AdminCompanyService;
import com.slop.orot.domain.company.dto.VerificationStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import okhttp3.Response;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/companies")
@RequiredArgsConstructor
public class AdminCompanyController {

    private final AdminCompanyService adminCompanyService;

    /**
     * 기업 목록 조회 API (관리자 전용)
     * 인증 상태별로 신청 시각 최신순으로 돌려준다. 가입만 하고 인증을 신청하지 않은 기업은 심사 중 목록에 나오지 않는다.
     *
     * @param verifyStatus PENDING(기본값), APPROVED, REJECTED
     * @return 200, 기업 목록. NOT_REQUESTED를 보내면 400(INVALID_INPUT)
     */
    @GetMapping
    public ResponseEntity<List<AdminCompanyResponse>> getCompanies(
            @RequestParam(defaultValue = "PENDING") VerificationStatus verifyStatus) {

        return ResponseEntity.ok(adminCompanyService.getCompanies(verifyStatus));
    }

    /**
     * 기업 승인·반려 API (관리자 전용)
     * 심사 중인 기업만 처리할 수 있다. 반려는 사유가 필수이고 승인은 선택이다.
     *
     * @param companyId 기업 ID
     * @param request   APPROVE 또는 REJECT, 사유
     * @return 200, 처리 결과. 기업이 없으면 404, 이미 처리됐거나 신청하지 않은 기업이면 409
     */
    @PatchMapping("/{companyId}/verification")
    public ResponseEntity<AdminCompanyResponse> process(
            @PathVariable Long companyId,
            @Valid @RequestBody CompanyVerificationRequest request) {
        return ResponseEntity.ok(adminCompanyService.process(companyId, request));
    }
}
