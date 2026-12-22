package com.slop.orot.domain.admin.service;

import com.slop.orot.domain.admin.dto.AdminEvaluationResponse;
import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 관리자의 AI 평가 관리 기능
 * 접근 권한은 SecurityConfig가 /api/admin/**를 ADMIN에게만 열어 막는다.
 * */
@Service
@RequiredArgsConstructor
public class AdminEvaluationService {

    private final EvaluationRepository evaluationRepository;

    /**
     * 실패(FAILED)한 평가를 최근 순으로 돌려준다.
     * 참여자는 익명 번호로만 나타내고 신원 정보는 담지 않는다.
     *
     * @return 실패한 평가 목록. 없으면 빈 목록
     */
    @Transactional(readOnly = true)
    public List<AdminEvaluationResponse> getFailedEvaluations() {
        return evaluationRepository.findFailedWithSubmission().stream()
                .map(AdminEvaluationResponse::from)
                .toList();
    }

    /**
     * 실패한 평가를 정해진 횟수만 다시 시도하도록 대기(PENDING) 상태로 되돌린다.
     * 시도 횟수는 0으로 되돌리고, 자동 재시도는 다시 돌지 않게 한다.
     * 평가 행을 잠그고 처리하므로 같은 평가를 동시에 재시도해도 한 번만 처리된다.
     * 평가 실행은 스케줄러가 이어받는데, 스케줄러는 문제 상태를 보지 않는다.
     * 그래서 숨김·취소 문제는 답안이 외부로 나가지 않도록 여기서 막는다.
     *
     * @param evaluationId 다시 시도할 평가 ID
     * @throws BusinessException EVALUATION_NOT_FOUND: 평가가 없을 때,
     *                           NOT_FAILED: 실패 상태가 아닐 때,
     *                           PROBLEM_NOT_EVALUABLE: 문제가 진행·마감 상태가 아닐 때
     */
    @Transactional
    public void retry(Long evaluationId) {
        Evaluation evaluation = evaluationRepository.findByIdForUpdate(evaluationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVALUATION_NOT_FOUND));

        if (!evaluation.isFailed()) {
            throw new BusinessException(ErrorCode.NOT_FAILED);
        }

        ProblemStatus problemStatus = evaluation.getSubmission().getProblem().getStatus();
        if (problemStatus != ProblemStatus.OPEN && problemStatus != ProblemStatus.CLOSED) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_EVALUABLE);
        }

        evaluation.requeueByAdmin();
    }
}