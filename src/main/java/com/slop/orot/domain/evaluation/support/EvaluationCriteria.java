package com.slop.orot.domain.evaluation.support;

import java.util.List;

// [EVAL-003] 기업 평가 기준을 코드가 나눈 결과. 번호는 목록 순서대로 R1.., D1..로 붙인다.
public record EvaluationCriteria(
        List<String> required,
        List<String> disqualifying,
        List<String> guidelines
) {
    public static String requiredId(int index) {
        return "R" + (index + 1);
    }

    public static String disqualifyingId(int index) {
        return "D" + (index + 1);
    }
}
