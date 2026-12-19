package com.slop.orot.domain.admin.controller;

import com.slop.orot.domain.admin.dto.AdminMemberListRequest;
import com.slop.orot.domain.admin.dto.AdminMemberListResponse;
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
}