package com.slop.orot.domain.problem.dto.company;

import com.slop.orot.domain.problem.entity.Problem;

import java.time.LocalDateTime;

/**
 * 문제 수정 응답. 수정된 문제의 ID와 마지막 수정 시각을 돌려준다.
 */
public record ProblemUpdateResponse(Long problemId, LocalDateTime updatedAt) {

    public static ProblemUpdateResponse from(Problem problem) {
        return new ProblemUpdateResponse(problem.getProblemId(), problem.getUpdatedAt());
    }
}
