package com.slop.orot.domain.problem.dto.company;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 내 기업의 문제 한 건 조회 응답. 임시 저장한 문제를 이어서 쓸 때 사용한다.
 * 평가 기준이 들어 있어 출제한 기업에게만 내려주고, 참여자 응답에는 쓰지 않는다.
 */
public record ProblemDetailResponse(
        Long problemId,
        ProblemStatus status,
        String title,
        String situation,
        String requirement,
        String criteria,
        LocalDateTime deadlineAt,
        Integer timeLimitMinutes,
        Set<String> tags,
        Set<String> fieldNames,
        LocalDateTime updatedAt
) {

    public static ProblemDetailResponse from(Problem problem, Set<String> fieldNames) {
        return new ProblemDetailResponse(
                problem.getProblemId(),
                problem.getStatus(),
                problem.getTitle(),
                problem.getSituation(),
                problem.getRequirement(),
                problem.getCriteria(),
                problem.getDeadlineAt(),
                problem.getTimeLimitMinutes(),
                // 지연 로딩 컬렉션을 트랜잭션 안에서 복사해 담는다
                Set.copyOf(problem.getTags()),
                fieldNames,
                problem.getUpdatedAt());
    }
}
