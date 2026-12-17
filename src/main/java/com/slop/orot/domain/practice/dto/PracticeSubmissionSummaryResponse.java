package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;

import java.time.LocalDateTime;

public record PracticeSubmissionSummaryResponse (
        Long practiceSubmissionId,
        Long practiceProblemId,
        String title,
        String fieldName,
        Difficulty difficulty,
        PracticeSubmissionStatus status,
        Integer totalScore,
        Boolean passed,
        LocalDateTime submittedAt
        ) { }
