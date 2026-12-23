package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.PracticeProblemStatus;

/**
 * 연습 문제 생성 결과
 *
 * @param practiceProblemId 저장된 문제 ID
 * @param status 항상 NEEDS_CHECK. 관리자가 확인한 뒤 공개한다
 * @param checkReason 검수에 걸린 이유. 걸린 것이 없으면 관리자 확인을 기다린다는 안내
 * @param attempts 형식 검증을 통과할 때까지 LLM에 요청한 횟수
 * */
public record PracticeProblemGenerateResponse(
        Long practiceProblemId,
        PracticeProblemStatus status,
        String checkReason,
        int attempts
) { }
