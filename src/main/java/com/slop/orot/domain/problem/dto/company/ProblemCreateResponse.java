package com.slop.orot.domain.problem.dto.company;

import com.slop.orot.domain.problem.entity.Problem;

import java.time.LocalDateTime;

/**
 * 문제 작성 응답. 저장된 문제의 ID와 마지막 수정 시각을 돌려준다.
 */
public record ProblemCreateResponse(Long problemId, LocalDateTime updatedAt) {

    public static ProblemCreateResponse from(Problem problem) {
        return new ProblemCreateResponse(problem.getProblemId(), problem.getUpdatedAt());
    }
}
