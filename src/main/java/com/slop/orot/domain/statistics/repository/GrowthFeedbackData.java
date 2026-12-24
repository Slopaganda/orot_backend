package com.slop.orot.domain.statistics.repository;

import java.time.LocalDateTime;

// 답안, 개인정보, 기업 내부 총평을 조회하지 않는다.
public record GrowthFeedbackData(
        Long evaluationId, Integer score, Boolean passed, String feedback, LocalDateTime evaluatedAt
) { }
