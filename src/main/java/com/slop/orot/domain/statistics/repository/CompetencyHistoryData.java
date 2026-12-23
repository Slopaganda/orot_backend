package com.slop.orot.domain.statistics.repository;

import java.time.LocalDateTime;

public record CompetencyHistoryData(
        Long fieldId, Long historyId, int proficiencyScore, int interestScore, LocalDateTime createdAt
) { }
