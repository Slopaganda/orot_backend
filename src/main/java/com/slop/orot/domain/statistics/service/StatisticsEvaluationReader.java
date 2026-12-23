package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.repository.CompanyEvaluationData;
import com.slop.orot.domain.statistics.repository.StatisticsEvaluationRepository;
import com.slop.orot.domain.statistics.support.EvaluatedProblem;
import com.slop.orot.domain.statistics.support.ProblemType;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class StatisticsEvaluationReader {

    private final StatisticsEvaluationRepository evaluationRepository;

    public List<EvaluatedProblem> readCompleted(Long userId) {
        List<EvaluatedProblem> result = new ArrayList<>();
        evaluationRepository.findCompletedPractice(userId).forEach(row -> result.add(new EvaluatedProblem(
                ProblemType.PRACTICE, row.submissionId(), row.problemId(), List.of(requireFieldId(row.fieldId())),
                row.difficulty(), Objects.requireNonNull(row.score()), Objects.requireNonNull(row.passed()),
                row.submittedAt())));

        Map<Long, List<CompanyEvaluationData>> companyRows = new LinkedHashMap<>();
        evaluationRepository.findCompletedCompany(userId).forEach(row ->
                companyRows.computeIfAbsent(row.evaluationId(), ignored -> new ArrayList<>()).add(row));
        companyRows.values().forEach(rows -> {
            CompanyEvaluationData first = rows.getFirst();
            result.add(new EvaluatedProblem(ProblemType.COMPANY, first.evaluationId(), first.problemId(),
                    rows.stream().map(row -> requireFieldId(row.fieldId())).toList(), null, 0,
                    Objects.requireNonNull(first.passed()), first.submittedAt()));
        });
        return List.copyOf(result);
    }

    private Long requireFieldId(Long fieldId) {
        if (fieldId == null) {
            throw new BusinessException(ErrorCode.FIELD_NOT_FOUND);
        }
        return fieldId;
    }
}
