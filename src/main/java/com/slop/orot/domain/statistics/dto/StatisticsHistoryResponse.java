package com.slop.orot.domain.statistics.dto;

import java.time.LocalDateTime;
import java.util.List;

public record StatisticsHistoryResponse(
        HistoryPeriod period, LocalDateTime asOf, LocalDateTime comparisonAt,
        List<FieldComparisonResponse> comparison, List<StatisticsHistoryPoint> points
) { }
