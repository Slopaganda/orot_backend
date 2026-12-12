package com.slop.orot.domain.problem.dto.company;

import com.slop.orot.domain.problem.entity.Problem;

import java.time.LocalDateTime;

/**
 * 문제 게시 응답. 게시된 문제의 ID와 게시 시각을 돌려준다.
 */
public record ProblemPublishResponse(Long problemId, LocalDateTime publishedAt) {

    public static ProblemPublishResponse from(Problem problem) {
        return new ProblemPublishResponse(problem.getProblemId(), problem.getPublishedAt());
    }
}
