package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.ConditionCheck;

import java.util.List;

public record PracticeJudgment (
        Long practiceCriteriaId,

        // FIND 항목에서만 쓴다. 답안에서 정답 값을 찾았다고 LLM이 판정했는지
        boolean met,

        // JUDGE 항목에서만 쓴다. 조건마다 충족 여부와 답안에서 옮긴 인용
        List<ConditionCheck> checks,

        String reason
        ) { }
