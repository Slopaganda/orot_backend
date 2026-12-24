package com.slop.orot.domain.practice.dto;

import java.util.List;

// 이 문제를 통과한 참여자에게만 보여 주는 정답과 해설
public record PracticeModelAnswerResponse (
        // 출제 의도. 문제를 어떻게 풀어야 하는지 적은 해설
        String explanation,

        // 평가 기준 순서대로 담은 항목별 정답
        List<PracticeModelAnswerItemResponse> items
        ) { }
