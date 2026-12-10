package com.slop.orot.domain.problem.dto;

import com.slop.orot.domain.problem.entity.Problem;

import java.time.LocalDateTime;

public record ProblemPublishResponse(Long problemId, LocalDateTime publishedAt) {

    public static ProblemPublishResponse from(Problem problem) {
        return new ProblemPublishResponse(problem.getProblemId(), problem.getPublishedAt());
    }
}
