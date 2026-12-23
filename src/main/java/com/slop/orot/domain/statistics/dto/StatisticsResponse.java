package com.slop.orot.domain.statistics.dto;

import java.time.LocalDateTime;
import java.util.List;

public record StatisticsResponse(
        LocalDateTime asOf, LocalDateTime updatedAt, EvaluationCounts evaluationCounts,
        Long primaryFieldId, double primaryFieldGrowth30Days, List<FieldCompetencyResponse> fields
) { }
