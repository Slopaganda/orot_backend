package com.slop.orot.domain.admin.controller;

import com.slop.orot.domain.admin.dto.AdminMemberListRequest;
import com.slop.orot.domain.admin.dto.AdminMemberListResponse;
import com.slop.orot.domain.admin.dto.AdminMemberResponse;
import com.slop.orot.domain.admin.dto.AdminMemberStatusRequest;
import com.slop.orot.domain.admin.service.AdminMemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/members")
@RequiredArgsConstructor
public class AdminMemberController {

    private final AdminMemberService adminMemberService;

    /**
     * 회원 목록 조회 API (관리자 전용)
     *
     * @param request 유형, 상태, 회원 ID 검색어, 페이지 (모두 선택)
     * @return 200, 회원 목록. 조건 값이 잘못되면 400(INVALID_INPUT)
     */
    @GetMapping
    public ResponseEntity<AdminMemberListResponse> getMembers(
            @Valid @ModelAttribute AdminMemberListRequest request) {
        return ResponseEntity.ok(adminMemberService.getMembers(request));
    }

    /**
     * 회원 비활성화·활성화 API (관리자 전용)
     *
     * @param memberId 대상 회원 ID
     * @param request  ACTIVE 또는 SUSPENDED, 사유
     * @return 200, 변경된 회원. 회원이 없으면 404, 관리자 계정이면 403, 탈퇴했거나 같은 상태면 409
     */
    @PatchMapping("/{memberId}/status")
    public ResponseEntity<AdminMemberResponse> changeStatus(
            @PathVariable Long memberId,
            @Valid @RequestBody AdminMemberStatusRequest request) {
        return ResponseEntity.ok(adminMemberService.changeStatus(memberId, request));
    }
}