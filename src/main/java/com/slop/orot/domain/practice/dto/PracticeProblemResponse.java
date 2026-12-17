package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.Difficulty;

import java.util.List;

public record PracticeProblemResponse (
        Long practiceProblemId,
        String title,
        String situation,
        String requirement,
        Long fieldId,
        String fieldName,
        Difficulty difficulty,
        Integer estimatedMinutes,
        Integer passScore,
        Integer maxAnswerLength,
        List<PracticeCriteriaResponse> criteria
        ) { }
