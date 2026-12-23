package com.slop.orot.domain.statistics.repository;

import com.slop.orot.domain.practice.entity.Difficulty;

import java.time.LocalDateTime;

public record PracticeEvaluationData(
        Long submissionId, Long problemId, Long fieldId, Difficulty difficulty,
        Integer score, Boolean passed, LocalDateTime submittedAt
) { }
