package com.slop.orot.domain.practice.dto;

import java.time.LocalDateTime;

public record PracticeSubmissionDetailResponse (
        Long practiceSubmissionId,
        PracticeProblemResponse problem,
        String content,
        LocalDateTime submittedAt,
        PracticeEvaluationResponse evaluation
        ) { }
