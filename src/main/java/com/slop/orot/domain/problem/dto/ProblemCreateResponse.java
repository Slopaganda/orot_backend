package com.slop.orot.domain.problem.dto;

import com.slop.orot.domain.problem.entity.Problem;

import java.time.LocalDateTime;

public record ProblemCreateResponse(Long problemId, LocalDateTime updatedAt) {

    public static ProblemCreateResponse from(Problem problem) {
        return new ProblemCreateResponse(problem.getProblemId(), problem.getUpdatedAt());
    }
}
