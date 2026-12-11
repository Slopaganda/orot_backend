package com.slop.orot.domain.user.dto;

import com.slop.orot.domain.practice.entity.Difficulty;

import java.time.LocalDateTime;

/**
 * [USER-003] 문제 풀이 내역의 한 줄. 답안 본문과 평가 내용은 넣지 않고, 상세 화면으로 갈 때 필요한 값만 담는다.
 * 실무 풀이에만 있는 값(companyName, expired)과 연습 풀이에만 있는 값(fieldName, difficulty, totalScore, passed)은
 * 다른 쪽에서는 null이다. expired만 연습 풀이에서 false다.
 *
 * @param type 실무(COMPANY)인지 연습(PRACTICE)인지
 * @param submissionId 상세 화면에서 쓸 풀이 ID. COMPANY면 실무 풀이 ID, PRACTICE면 연습 풀이 ID
 * @param problemId 문제 ID. COMPANY면 실무 문제 ID, PRACTICE면 연습 문제 ID
 * @param title 문제 제목
 * @param status 풀이 상태. COMPANY면 DRAFT·SUBMITTED·EVALUATING·FAILED·PASSED·EXPIRED,
 *               PRACTICE면 EVALUATING·DONE·FAILED
 * @param activityAt 정렬 기준 시각. 제출했으면 제출 시각, 실무 풀이를 아직 제출하지 않았으면 마지막으로 저장한 시각
 *                   (다시 참여한 시각, 임시 저장한 시각 중 늦은 쪽)
 * @param companyName 출제 기업 이름 (COMPANY만)
 * @param expired 작성 중인 실무 풀이의 마감 시각이 지났는지 (SUB-003 목록과 같은 기준)
 * @param fieldName 분야 이름 (PRACTICE만)
 * @param difficulty 난이도 (PRACTICE만)
 * @param totalScore 총점 0~100, 채점 전이면 null (PRACTICE만)
 * @param passed 통과 여부, 채점 전이면 null (PRACTICE만)
 * */
public record SolutionHistoryItemResponse(
        SolutionType type,
        Long submissionId,
        Long problemId,
        String title,
        String status,
        LocalDateTime activityAt,
        String companyName,
        boolean expired,
        String fieldName,
        Difficulty difficulty,
        Integer totalScore,
        Boolean passed
) {
}
