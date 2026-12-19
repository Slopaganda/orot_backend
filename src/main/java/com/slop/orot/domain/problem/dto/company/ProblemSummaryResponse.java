package com.slop.orot.domain.problem.dto.company;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;

import java.time.LocalDateTime;

/**
 * 기업의 출제 문제 목록의 한 줄. 본문은 넣지 않는다.
 * 참여자 수는 숫자만 내려주며 참여자의 신원은 담지 않는다.
 * deadlineAt은 임시 저장 중이면 null일 수 있다.
 */
public record ProblemSummaryResponse(
        Long problemId,
        String title,
        ProblemStatus status,
        LocalDateTime deadlineAt,
        LocalDateTime updatedAt,
        long participantCount
) {

    public static ProblemSummaryResponse from(Problem problem, long participantCount) {
        return new ProblemSummaryResponse(
                problem.getProblemId(),
                problem.getTitle(),
                problem.getStatus(),
                problem.getDeadlineAt(),
                problem.getUpdatedAt(),
                participantCount
        );
    }
}
