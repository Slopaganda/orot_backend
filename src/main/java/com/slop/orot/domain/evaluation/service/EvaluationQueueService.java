package com.slop.orot.domain.evaluation.service;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.evaluation.support.EvaluationRetryPolicy;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EvaluationQueueService {

    // 마감 시각이 지났으면 자동 마감(PROB-006) 전이라 OPEN이어도 평가한다. 취소·숨김 문제는 평가하지 않는다.
    private static final EnumSet<ProblemStatus> EVALUABLE_PROBLEM_STATUSES =
            EnumSet.of(ProblemStatus.OPEN, ProblemStatus.CLOSED);
    private static final int ENQUEUE_BATCH_SIZE = 500;

    private final SubmissionRepository submissionRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationRetryPolicy retryPolicy;

    /**
     * [EVAL-001] 마감이 지난 문제의 제출 풀이마다 평가(PENDING)를 만들고 풀이를 평가 중(EVALUATING)으로 바꾼다.
     * 작성 중·만료·취소한 풀이는 SUBMITTED가 아니라 대상이 아니다.
     *
     * @param now 기준 시각
     * @return 새로 만든 평가 수
     * */
    @Transactional
    public int enqueue(LocalDateTime now) {
        List<Submission> submissions = submissionRepository.findSubmittedAfterDeadlineForUpdate(
                now, EVALUABLE_PROBLEM_STATUSES, PageRequest.of(0, ENQUEUE_BATCH_SIZE));

        for (Submission submission : submissions) {
            submission.startEvaluation();
            evaluationRepository.save(Evaluation.builder().submission(submission).build());
        }
        return submissions.size();
    }

    /**
     * FAILED로 멈춘 뒤 정해진 시간이 지난 평가를 PENDING으로 돌린다. 일시적인 OpenAI 장애에서 회복하려는 것이다.
     * 기다리는 시간은 누적 실패 횟수마다 다르다(EvaluationRetryPolicy). 마지막 묶음까지 실패하면 다시 돌리지 않는다.
     * 풀이는 그동안 계속 평가 중(EVALUATING)이다.
     *
     * @param now 기준 시각
     * @return 다시 돌린 평가 수
     * */
    @Transactional
    public int requeueFailed(LocalDateTime now) {
        int requeued = 0;
        for (EvaluationRetryPolicy.Wait wait : retryPolicy.waits()) {
            List<Evaluation> failed = evaluationRepository.findRequeueableForUpdate(
                    wait.minFailures(), wait.maxFailures(), now.minus(wait.delay()),
                    PageRequest.of(0, ENQUEUE_BATCH_SIZE));
            failed.forEach(Evaluation::requeue);
            requeued += failed.size();
        }
        return requeued;
    }
}
