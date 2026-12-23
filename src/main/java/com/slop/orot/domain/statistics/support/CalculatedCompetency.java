package com.slop.orot.domain.statistics.support;

public record CalculatedCompetency(
        Long fieldId,
        int proficiencyScore,
        int interestScore,
        int practiceCount,
        int companyCount,
        int passedCount
) { }
