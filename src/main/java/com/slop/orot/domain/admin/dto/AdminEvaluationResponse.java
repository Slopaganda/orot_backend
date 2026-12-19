package com.slop.orot.domain.admin.dto;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.entity.EvaluationStatus;

import java.time.LocalDateTime;

public record AdminEvaluationResponse(
        Long evaluationId,
        Long problemId,
        String anonymousNo,
        EvaluationStatus status,
        int retryCount,
        LocalDateTime createdAt
) {
    public static AdminEvaluationResponse from(Evaluation evaluation) {
        return new AdminEvaluationResponse(
                evaluation.getEvaluationId(),
                evaluation.getSubmission().getProblem().getProblemId(),
                evaluation.getSubmission().getAnonymousNo(),
                evaluation.getStatus(),
                evaluation.getRetryCount(),
                evaluation.getCreatedAt()
        );
    }
}