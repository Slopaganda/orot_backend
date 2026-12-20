package com.slop.orot.domain.answerreview.dto;

import com.slop.orot.domain.answerreview.repository.ProblemReviewStats;

import java.time.LocalDateTime;
import java.util.List;

/**
 * [MATCH-001] 답안 검토 목록 응답. 요약 숫자와 필터별 개수는 필터와 상관없이 내 기업의 마감 문제 전체로 센다.
 * 페이지 필드는 기업 문제 목록(ProblemListResponse)과 같은 모양이다.
 * */
public record AnswerReviewListResponse(
        Summary summary,
        Counts counts,
        List<Item> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    // 통과 답안 수 합, 아직 연락 안 한 통과 답안 수 합, AI 평가 중인 문제 수. 평가 중인 문제의 답안은 합에 넣지 않는다.
    public record Summary(long passTotal, long uncontactedTotal, long evaluatingCount) {
    }

    // 상태 필터별 문제 수
    public record Counts(long all, long reviewable, long evaluating) {
    }

    // AI 평가 중이면 통과 답안을 아직 볼 수 없으므로 passCount, contactCount는 null이다.
    public record Item(
            Long problemId,
            String title,
            List<String> fieldNames,
            String status,
            ReviewState reviewState,
            LocalDateTime deadlineAt,
            long submissionCount,
            Long passCount,
            Long contactCount
    ) {
        public static Item from(ProblemReviewStats stats, List<String> fieldNames) {
            boolean evaluating = stats.reviewState() == ReviewState.EVALUATING;
            return new Item(
                    stats.problemId(),
                    stats.title(),
                    fieldNames,
                    stats.status(),
                    stats.reviewState(),
                    stats.deadlineAt(),
                    stats.submissionCount(),
                    evaluating ? null : stats.passCount(),
                    evaluating ? null : stats.contactCount());
        }
    }
}
