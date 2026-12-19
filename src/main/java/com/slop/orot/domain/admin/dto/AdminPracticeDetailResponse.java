package com.slop.orot.domain.admin.dto;

import com.slop.orot.domain.practice.entity.*;

import java.time.LocalDateTime;
import java.util.List;

public record AdminPracticeDetailResponse(
        Long practiceProblemId,
        String title,
        Long fieldId,
        String fieldName,
        Difficulty difficulty,
        Integer estimatedMinutes,
        PracticeProblemStatus status,
        String checkReason,
        LocalDateTime createdAt,
        String situation,
        String requirement,
        String intent,
        String formula,
        Integer passScore,
        List<Criteria> criteria
) {
    public record Criteria(
            Long practiceCriteriaId,
            CriteriaType itemType,
            String item,
            String expectedValue,
            List<String> conditions,
            Integer maxScore
    ) {

        public static Criteria from(PracticeCriteria criteria) {
            return new Criteria(
                    criteria.getPracticeCriteriaId(),
                    criteria.getItemType(),
                    criteria.getItem(),
                    criteria.getExpectedValue(),
                    criteria.getConditions(),
                    criteria.getMaxScore()
            );
        }
    }

    public static AdminPracticeDetailResponse of(PracticeProblem problem, List<PracticeCriteria> criteria) {
        return new AdminPracticeDetailResponse(
                problem.getPracticeProblemId(),
                problem.getTitle(),
                problem.getField().getFieldId(),
                problem.getField().getFieldName(),
                problem.getDifficulty(),
                problem.getEstimatedMinutes(),
                problem.getStatus(),
                problem.getCheckReason(),
                problem.getCreatedAt(),
                problem.getSituation(),
                problem.getRequirement(),
                problem.getIntent(),
                problem.getFormula(),
                problem.getPassScore(),
                criteria.stream().map(Criteria::from).toList()
        );
    }
}
