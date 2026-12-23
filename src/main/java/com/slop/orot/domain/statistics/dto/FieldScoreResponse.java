package com.slop.orot.domain.statistics.dto;

public record FieldScoreResponse(
        Long fieldId, String fieldName, boolean evaluated, double proficiencyScore, int interestScore, int level
) { }
