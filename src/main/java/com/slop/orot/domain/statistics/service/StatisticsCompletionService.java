package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.repository.StatisticsEvaluationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StatisticsCompletionService {

    private final StatisticsEvaluationRepository evaluationRepository;
    private final CompetencyRefreshService refreshService;

    public void refreshPractice(Long practiceSubmissionId) {
        evaluationRepository.findCompletedPracticeUserId(practiceSubmissionId).ifPresent(refreshService::refresh);
    }

    public void refreshCompany(Long evaluationId) {
        evaluationRepository.findCompletedCompanyUserId(evaluationId).ifPresent(refreshService::refresh);
    }
}
