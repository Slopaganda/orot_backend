package com.slop.orot.domain.problem.dto;

import com.slop.orot.domain.problem.entity.Problem;

import java.time.LocalDateTime;

public record ProblemUpdateResponse(Long problemId, LocalDateTime updatedAt) {

    public static ProblemUpdateResponse from(Problem problem) {
        return new ProblemUpdateResponse(problem.getProblemId(), problem.getUpdatedAt());
    }
}
