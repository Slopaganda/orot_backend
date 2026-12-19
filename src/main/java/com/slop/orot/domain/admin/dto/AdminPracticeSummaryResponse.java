package com.slop.orot.domain.admin.dto;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeProblemStatus;

import java.time.LocalDateTime;

public record AdminPracticeSummaryResponse(
        Long practiceProblemId,
        String title,
        Long fieldId,
        String fieldName,
        Difficulty difficulty,
        Integer estimatedMinutes,
        PracticeProblemStatus status,
        String checkReason,
        LocalDateTime createdAt
) {
    public static AdminPracticeSummaryResponse from(PracticeProblem problem) {
        return new AdminPracticeSummaryResponse(
                problem.getPracticeProblemId(),
                problem.getTitle(),
                problem.getField().getFieldId(),
                problem.getField().getFieldName(),
                problem.getDifficulty(),
                problem.getEstimatedMinutes(),
                problem.getStatus(),
                problem.getCheckReason(),
                problem.getCreatedAt()
        );
    }
}
