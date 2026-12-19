package com.slop.orot.domain.problem.dto.company;

import java.util.List;

/**
 * 기업의 출제 문제 목록 응답. 문제 목록과 페이지 정보를 돌려준다.
 */
public record ProblemListResponse(
        List<ProblemSummaryResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
