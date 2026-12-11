package com.slop.orot.domain.practice.dto;

import java.util.List;

public record PracticeSubmissionListResponse (
        List<PracticeSubmissionSummaryResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
        ) { }
