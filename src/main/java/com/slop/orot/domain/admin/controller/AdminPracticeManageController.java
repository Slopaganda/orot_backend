package com.slop.orot.domain.admin.controller;

import com.slop.orot.domain.admin.dto.AdminPracticeDetailResponse;
import com.slop.orot.domain.admin.dto.AdminPracticeSummaryResponse;
import com.slop.orot.domain.admin.dto.AdminPracticeUpdateRequest;
import com.slop.orot.domain.admin.service.AdminPracticeManageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/practice-problems")
@RequiredArgsConstructor
public class AdminPracticeManageController {

    private final AdminPracticeManageService adminPracticeManageService;

    /**
     * 연습 문제 목록 API (관리자 전용)
     *
     * @return 모든 연습 문제, 최근에 만든 것부터
     * */
    @GetMapping
    public List<AdminPracticeSummaryResponse> getProblems() {
        return adminPracticeManageService.getProblems();
    }

    /**
     * 연습 문제 상세 API (관리자 전용)
     *
     * @param practiceProblemId 연습 문제 ID
     * @return 문제 내용, 검수 사유, 평가 기준
     * @throws com.slop.orot.global.exception.BusinessException PRACTICE_PROBLEM_NOT_FOUND: 문제가 없을 때
     * */
    @GetMapping("/{practiceProblemId}")
    public AdminPracticeDetailResponse getProblem(@PathVariable Long practiceProblemId) {
        return adminPracticeManageService.getProblem(practiceProblemId);
    }

    /**
     * 연습 문제 수정·공개 API (관리자 전용)
     *
     * @param practiceProblemId 연습 문제 ID
     * @param request 제목, 상황, 요구사항, 공개 여부
     * @return 저장한 뒤의 문제 내용과 검사 결과
     * @throws com.slop.orot.global.exception.BusinessException PRACTICE_PROBLEM_NOT_FOUND: 문제가 없을 때
     * */
    @PutMapping("/{practiceProblemId}")
    public AdminPracticeDetailResponse updateProblem(@PathVariable Long practiceProblemId,
                                                     @Valid @RequestBody AdminPracticeUpdateRequest request) {
        return adminPracticeManageService.updateProblem(practiceProblemId, request);
    }
}