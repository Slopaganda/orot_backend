package com.slop.orot.domain.problem.dto.user;

import java.util.List;

/**
 * 참여자용 문제 목록 응답. 문제 카드 목록과 페이지 정보를 돌려준다.
 */
public record ProblemListResponse(
        List<ProblemSummaryResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
