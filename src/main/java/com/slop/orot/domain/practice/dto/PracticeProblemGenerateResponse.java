package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.PracticeProblemStatus;

/**
 * 연습 문제 생성 결과
 *
 * @param practiceProblemId 저장된 문제 ID
 * @param status 검수를 통과하면 PUBLISHED, 걸리면 NEEDS_CHECK
 * @param checkReason NEEDS_CHECK가 된 이유. PUBLISHED면 null
 * @param attempts 형식 검증을 통과할 때까지 LLM에 요청한 횟수
 * */
public record PracticeProblemGenerateResponse(
        Long practiceProblemId,
        PracticeProblemStatus status,
        String checkReason,
        int attempts
) { }
