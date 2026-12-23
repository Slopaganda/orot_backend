package com.slop.orot.domain.statistics.support;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class CompetencyCalculator {

    // 완료된 평가를 재집계하므로 호출 횟수나 평가를 읽는 순서에 따라 결과가 달라지지 않는다.
    public List<CalculatedCompetency> calculate(List<EvaluatedProblem> evaluations) {
        Map<EvaluationKey, EvaluatedProblem> uniqueEvaluations = new HashMap<>();
        for (EvaluatedProblem evaluation : evaluations) {
            EvaluationKey key = new EvaluationKey(evaluation.type(), evaluation.evaluationId());
            EvaluatedProblem previous = uniqueEvaluations.putIfAbsent(key, evaluation);
            if (previous != null && !previous.equals(evaluation)) {
                throw new IllegalArgumentException("같은 평가에 서로 다른 계산 데이터가 있습니다.");
            }
        }

        Map<Long, FieldTotals> totalsByField = new HashMap<>();
        for (EvaluatedProblem evaluation : uniqueEvaluations.values()) {
            int earned = earnedProficiency(evaluation);
            ProblemKey problemKey = new ProblemKey(evaluation.type(), evaluation.problemId());
            for (Long fieldId : evaluation.fieldIds()) {
                FieldTotals totals = totalsByField.computeIfAbsent(fieldId, ignored -> new FieldTotals());
                totals.bestByProblem.merge(problemKey, earned, Math::max);
                // 기존 프로젝트의 LocalDateTime은 한국 현지 시각이다. 평가일 대신 제출일을 사용한다.
                totals.activityDates.add(evaluation.submittedAt().toLocalDate());
                if (evaluation.type() == ProblemType.PRACTICE) {
                    totals.practiceCount++;
                } else {
                    totals.companyCount++;
                }
                if (evaluation.passed()) {
                    totals.passedCount++;
                }
            }
        }

        List<CalculatedCompetency> result = new ArrayList<>();
        totalsByField.forEach((fieldId, totals) -> result.add(new CalculatedCompetency(
                fieldId,
                Math.toIntExact(totals.bestByProblem.values().stream().mapToLong(Integer::longValue).sum()),
                (int) Math.min(100, 2L * totals.bestByProblem.size() + totals.activityDates.size()),
                totals.practiceCount, totals.companyCount, totals.passedCount)));
        result.sort(Comparator.comparing(CalculatedCompetency::fieldId));
        return List.copyOf(result);
    }

    private int earnedProficiency(EvaluatedProblem evaluation) {
        if (!evaluation.passed()) {
            return 0;
        }
        if (evaluation.type() == ProblemType.COMPANY) {
            return 300 / evaluation.fieldIds().size();
        }
        int multiplier = switch (evaluation.difficulty()) {
            case BEGINNER -> 1;
            case INTERMEDIATE -> 2;
            case ADVANCED -> 4;
        };
        return evaluation.score() * multiplier;
    }

    private record EvaluationKey(ProblemType type, Long evaluationId) { }

    private record ProblemKey(ProblemType type, Long problemId) { }

    private static class FieldTotals {
        private final Map<ProblemKey, Integer> bestByProblem = new HashMap<>();
        private final Set<LocalDate> activityDates = new HashSet<>();
        private int practiceCount;
        private int companyCount;
        private int passedCount;
    }
}
