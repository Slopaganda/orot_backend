package com.slop.orot.domain.statistics.dto;

import java.time.LocalDateTime;
import java.util.List;

public record StatisticsHistoryPoint(LocalDateTime at, List<FieldScoreResponse> fields) { }
