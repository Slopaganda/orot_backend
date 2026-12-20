package com.slop.orot.domain.answerreview.repository;

import com.slop.orot.domain.answerreview.dto.ReviewFilter;

/**
 * [MATCH-001] 내 기업의 마감 문제 전체 집계. 필터와 상관없는 요약 숫자와 필터별 문제 수를 담는다.
 * 통과 답안 합과 연락 안 한 답안 합은 검토 가능한 문제만 더한다.
 * */
public record ReviewTotals(
        long allCount,
        long reviewableCount,
        long evaluatingCount,
        long passTotal,
        long uncontactedTotal
) {
    public long countOf(ReviewFilter filter) {
        return switch (filter) {
            case ALL -> allCount;
            case REVIEWABLE -> reviewableCount;
            case EVALUATING -> evaluatingCount;
        };
    }
}
