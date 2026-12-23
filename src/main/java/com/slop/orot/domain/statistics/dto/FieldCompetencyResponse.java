package com.slop.orot.domain.statistics.dto;

public record FieldCompetencyResponse(
        Long fieldId, String fieldName, boolean evaluated,
        double proficiencyScore, int interestScore, int level,
        int practiceCount, int companyCount, int passedCount,
        Integer nextLevel, Double nextLevelScore, double remainingScore
) { }
