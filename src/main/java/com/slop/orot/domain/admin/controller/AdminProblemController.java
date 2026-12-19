package com.slop.orot.domain.admin.controller;

import com.slop.orot.domain.admin.dto.AdminProblemListRequest;
import com.slop.orot.domain.admin.dto.AdminProblemListResponse;
import com.slop.orot.domain.admin.service.AdminProblemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/problems")
@RequiredArgsConstructor
public class AdminProblemController {

    private final AdminProblemService adminProblemService;

    /**
     * 문제 목록 조회 API (관리자 전용)
     *
     * @param request 상태, 검색어, 페이지 (모두 선택)
     * @return 200, 문제 목록. 조건 값이 잘못되면 400(INVALID_INPUT)
     */
    @GetMapping
    public ResponseEntity<AdminProblemListResponse> getProblems(
            @Valid @ModelAttribute AdminProblemListRequest request) {
        return ResponseEntity.ok(adminProblemService.getProblems(request));
    }
}