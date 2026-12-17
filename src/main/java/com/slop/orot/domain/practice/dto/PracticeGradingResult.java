package com.slop.orot.domain.practice.dto;

import java.util.List;

// LLM 답변에서 읽어 낸 채점 판정. 점수는 들어 있지 않다
public record PracticeGradingResult (
        List<PracticeJudgment> practiceJudgments,
        String summary
        ) { }
