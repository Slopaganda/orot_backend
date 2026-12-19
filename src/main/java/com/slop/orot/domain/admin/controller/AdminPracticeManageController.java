package com.slop.orot.domain.admin.controller;

import com.slop.orot.domain.admin.dto.AdminPracticeDetailResponse;
import com.slop.orot.domain.admin.dto.AdminPracticeSummaryResponse;
import com.slop.orot.domain.admin.service.AdminPracticeManageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}