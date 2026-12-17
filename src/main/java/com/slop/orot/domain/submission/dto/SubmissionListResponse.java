package com.slop.orot.domain.submission.dto;

import java.util.List;

// [SUB-003] 내 풀이 목록 응답
public record SubmissionListResponse(
        List<SubmissionSummaryResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
