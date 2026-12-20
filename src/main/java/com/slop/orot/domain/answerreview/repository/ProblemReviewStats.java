package com.slop.orot.domain.answerreview.repository;

import com.slop.orot.domain.answerreview.dto.ReviewState;

import java.time.LocalDateTime;

/**
 * [MATCH-001] 마감한 문제 하나의 답안 개수 집계.
 * submissionCount는 제출 이후 상태(SUBMITTED, EVALUATING, FAILED, PASSED)만 센다(기업 문제 목록의 참여자 수와 같은 기준).
 * evaluatingCount는 아직 평가가 끝나지 않은 풀이(SUBMITTED, EVALUATING) 수, contactCount는 이 기업이 한 연락처 요청 수다.
 * */
public record ProblemReviewStats(
        Long problemId,
        String title,
        String status,
        LocalDateTime deadlineAt,
        long submissionCount,
        long passCount,
        long evaluatingCount,
        long contactCount
) {
    public ReviewState reviewState() {
        return evaluatingCount > 0 ? ReviewState.EVALUATING : ReviewState.REVIEWABLE;
    }
}
