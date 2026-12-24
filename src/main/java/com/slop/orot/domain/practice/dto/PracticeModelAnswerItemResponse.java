package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.CriteriaType;

import java.util.List;

public record PracticeModelAnswerItemResponse (
        Long practiceCriteriaId,
        CriteriaType itemType,
        String item,

        // FIND 항목의 정답 값. JUDGE 항목이면 null
        String expectedValue,

        // JUDGE 항목에서 답안에 들어가야 하는 내용. FIND 항목이면 null
        List<String> conditions
        ) { }
