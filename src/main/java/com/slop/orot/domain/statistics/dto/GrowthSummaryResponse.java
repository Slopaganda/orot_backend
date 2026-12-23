package com.slop.orot.domain.statistics.dto;

import java.time.LocalDateTime;

public record GrowthSummaryResponse(
        String summary, LocalDateTime createdAt, int evaluatedCount, int currentEvaluatedCount,
        int requiredEvaluatedCount, int remainingEvaluations, boolean canGenerate,
        String unavailableReason, LocalDateTime nextAvailableAt
) { }
