package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.Verdict;

import java.util.List;

public record PracticeScoreResponse (
        Long practiceCriteriaId,
        CriteriaType itemType,
        String item,
        Integer maxScore,
        Integer score,
        Verdict verdict,
        String reason,

        // JUDGE 항목의 조건별 결과. FIND 항목이면 null
        List<PracticeConditionCheckResponse> checks
        ) { }
