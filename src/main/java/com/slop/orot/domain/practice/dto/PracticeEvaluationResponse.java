package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;

import java.time.LocalDateTime;
import java.util.List;

// 채점이 끝나지(DONE) 않았으면 status만 채우고 나머지는 null
public record PracticeEvaluationResponse (
        PracticeSubmissionStatus status,
        Integer totalScore,
        Integer passScore,
        Boolean passed,
        String summary,
        LocalDateTime evaluatedAt,
        List<PracticeScoreResponse> items
        ) { }
