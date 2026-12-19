package com.slop.orot.domain.admin.dto;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;

import java.time.LocalDateTime;

/**
 * 관리자에게 보여 주는 문제 요약 정보
 */
public record AdminProblemResponse(
        Long problemId,
        String title,
        String companyName,
        ProblemStatus status,
        LocalDateTime deadlineAt
) {
    /**
     * 문제 엔티티를 응답으로 바꾼다.
     *
     * @param problem 문제
     * @return 응답
     */
    public static AdminProblemResponse from(Problem problem) {
        return new AdminProblemResponse(
                problem.getProblemId(),
                problem.getTitle(),
                problem.getCompany().getCompanyName(),
                problem.getStatus(),
                problem.getDeadlineAt());
    }
}