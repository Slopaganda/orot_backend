package com.slop.orot.domain.statistics.dto;

public record FieldComparisonResponse(
        FieldScoreResponse current, FieldScoreResponse previous, double proficiencyChange, int interestChange
) { }
