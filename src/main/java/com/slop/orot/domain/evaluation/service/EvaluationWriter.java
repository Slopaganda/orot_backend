package com.slop.orot.domain.evaluation.service;

import com.slop.orot.domain.evaluation.dto.EvaluationDetails;
import com.slop.orot.domain.evaluation.dto.EvaluationInput;
import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.notification.service.NotificationService;
import com.slop.orot.domain.problem.entity.Problem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * [EVAL-002~004] 평가 입력을 읽고 결과를 기록한다. 각 메서드가 짧은 트랜잭션 하나다.
 * LLM 호출은 CompanyEvaluationService가 트랜잭션 밖에서 한다.
 * */
@Service
@RequiredArgsConstructor
public class EvaluationWriter {

    private final EvaluationRepository evaluationRepository;
    private final NotificationService notificationService;
    private final JsonMapper jsonMapper;

    // 평가할 차례(PENDING)면 입력을 꺼내고, 그사이 끝났으면 빈 값을 돌려준다.
    @Transactional(readOnly = true)
    public Optional<EvaluationInput> loadPending(Long evaluationId) {
        return evaluationRepository.findWithSubmissionAndProblemById(evaluationId)
                .filter(Evaluation::isPending)
                .map(evaluation -> {
                    Problem problem = evaluation.getSubmission().getProblem();
                    return new EvaluationInput(evaluationId, evaluation.getSubmission().getContent(),
                            problem.getSituation(), problem.getRequirement(), problem.getCriteria());
                });
    }

    // [EVAL-004] 평가 결과를 저장하고 풀이를 PASSED 또는 FAILED로 바꾼 뒤 참여자에게 알린다.
    @Transactional
    public void complete(Long evaluationId, boolean passed, String companySummary, String participantFeedback,
                         EvaluationDetails details, String modelName) {
        findPendingForUpdate(evaluationId).ifPresent(evaluation -> {
            evaluation.complete(passed, companySummary, participantFeedback,
                    jsonMapper.writeValueAsString(details), modelName, LocalDateTime.now());
            evaluation.getSubmission().finishEvaluation(passed);
            notificationService.notifyEvaluationResult(evaluation.getSubmission(), passed);
        });
    }

    // [EVAL-002] 검토에서 걸린 답안. 평가는 INVALID, 풀이는 FAILED. 참여자에게는 기준 미달과 같이 알린다.
    @Transactional
    public void invalidate(Long evaluationId, String participantFeedback, EvaluationDetails details, String modelName) {
        findPendingForUpdate(evaluationId).ifPresent(evaluation -> {
            evaluation.invalidate(participantFeedback, jsonMapper.writeValueAsString(details),
                    modelName, LocalDateTime.now());
            evaluation.getSubmission().finishEvaluation(false);
            notificationService.notifyEvaluationResult(evaluation.getSubmission(), false);
        });
    }

    // LLM 호출 실패를 센다. 평가 오류는 기준 미달과 구분해야 하므로 풀이는 평가 중(EVALUATING)으로 둔다.
    @Transactional
    public void recordFailure(Long evaluationId, int maxRetries) {
        findPendingForUpdate(evaluationId)
                .ifPresent(evaluation -> evaluation.recordFailure(maxRetries, LocalDateTime.now()));
    }

    private Optional<Evaluation> findPendingForUpdate(Long evaluationId) {
        return evaluationRepository.findByIdForUpdate(evaluationId).filter(Evaluation::isPending);
    }
}
