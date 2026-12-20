package com.slop.orot.domain.problem.dto.company;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;

import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 기업의 출제 문제 목록의 한 줄. 본문은 넣지 않는다.
 * 참여자 수는 숫자만 내려주며 참여자의 신원은 담지 않는다.
 * deadlineAt은 임시 저장 중이면 null일 수 있다.
 * filledCount는 임시 저장 문제만 채운다. 상황·요구사항·평가 기준 3개 중 작성한 개수(0~3)이고, 그 밖의 상태는 null이다.
 */
public record ProblemSummaryResponse(
        Long problemId,
        String title,
        ProblemStatus status,
        LocalDateTime deadlineAt,
        LocalDateTime updatedAt,
        long participantCount,
        List<String> fields,
        Integer filledCount
) {

    public static ProblemSummaryResponse from(Problem problem, long participantCount, List<String> fields) {
        return new ProblemSummaryResponse(
                problem.getProblemId(),
                problem.getTitle(),
                problem.getStatus(),
                problem.getDeadlineAt(),
                problem.getUpdatedAt(),
                participantCount,
                fields,
                problem.getStatus() == ProblemStatus.DRAFT ? countFilled(problem) : null
        );
    }

    // 상황, 요구사항, 평가 기준 중 내용이 있는 항목 수
    private static int countFilled(Problem problem) {
        int count = 0;
        if (StringUtils.hasText(problem.getSituation())) count++;
        if (StringUtils.hasText(problem.getRequirement())) count++;
        if (StringUtils.hasText(problem.getCriteria())) count++;
        return count;
    }
}
