package com.slop.orot.domain.statistics.support;

import com.slop.orot.domain.practice.entity.Difficulty;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

// 정상 완료된 평가의 계산용 데이터. 답안, 개인정보, 비공개 평가 내용은 읽지 않는다.
public record EvaluatedProblem(
        ProblemType type,
        Long evaluationId,
        Long problemId,
        List<Long> fieldIds,
        Difficulty difficulty,
        int score,
        boolean passed,
        LocalDateTime submittedAt
) {
    public EvaluatedProblem {
        Objects.requireNonNull(type);
        Objects.requireNonNull(evaluationId);
        Objects.requireNonNull(problemId);
        Objects.requireNonNull(submittedAt);
        fieldIds = List.copyOf(fieldIds);
        if (fieldIds.isEmpty() || fieldIds.size() > 6
                || fieldIds.stream().distinct().count() != fieldIds.size()) {
            throw new IllegalArgumentException("평가한 문제에는 서로 다른 분야가 1~6개 있어야 합니다.");
        }
        if (type == ProblemType.PRACTICE) {
            Objects.requireNonNull(difficulty);
            if (fieldIds.size() != 1 || score < 0 || score > 100) {
                throw new IllegalArgumentException("연습 평가는 분야가 1개이고 점수가 0~100이어야 합니다.");
            }
        }
    }
}
