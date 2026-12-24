package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;
import com.slop.orot.domain.village.dto.PointRewardResponse;

import java.time.LocalDateTime;
import java.util.List;

// 채점이 끝나지(DONE) 않았으면 status만 채우고 나머지는 null
// reward는 이 풀이로 마을 포인트를 받았을 때만 채운다
// modelAnswer는 이 문제를 한 번이라도 통과한 참여자에게만 채운다
public record PracticeEvaluationResponse (
        PracticeSubmissionStatus status,
        Integer totalScore,
        Integer passScore,
        Boolean passed,
        String summary,
        LocalDateTime evaluatedAt,
        List<PracticeScoreResponse> items,
        PointRewardResponse reward,
        PracticeModelAnswerResponse modelAnswer
        ) { }
