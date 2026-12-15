package com.slop.orot.domain.evaluation.service;

import com.slop.orot.domain.evaluation.entity.EvaluationStatus;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.global.config.AsyncConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * [EVAL-001~004] 1분마다 마감된 풀이를 평가 대기열에 올리고, 기다리는 평가를 실행기에 넘긴다.
 * 처음 실패한 평가는 정해진 시간 뒤 한 번 더 대기열에 올린다.
 * 평가는 실행기에서 돌아서 스케줄러 스레드(문제 자동 마감과 같이 씀)를 오래 막지 않는다.
 * 서버가 한 대일 때만 맞다. 여러 대면 같은 평가를 다른 서버도 집을 수 있다.
 * */
@Slf4j
@Component
public class EvaluationScheduler {

    private final EvaluationQueueService evaluationQueueService;
    private final EvaluationRepository evaluationRepository;
    private final CompanyEvaluationService companyEvaluationService;
    private final TaskExecutor executor;
    private final int batchSize;
    private final int maxRetries;
    private final Duration retryDelay;
    // 실행기에 넘겼고 아직 끝나지 않은 평가 ID. 다음 차례에 같은 평가를 또 넘기지 않는다.
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    public EvaluationScheduler(
            EvaluationQueueService evaluationQueueService,
            EvaluationRepository evaluationRepository,
            CompanyEvaluationService companyEvaluationService,
            @Qualifier(AsyncConfig.COMPANY_EVALUATION_EXECUTOR) TaskExecutor executor,
            @Value("${company.evaluation.batch-size}") int batchSize,
            @Value("${company.evaluation.max-retries}") int maxRetries,
            @Value("${company.evaluation.retry-delay-minutes}") long retryDelayMinutes) {
        this.evaluationQueueService = evaluationQueueService;
        this.evaluationRepository = evaluationRepository;
        this.companyEvaluationService = companyEvaluationService;
        this.executor = executor;
        this.batchSize = batchSize;
        this.maxRetries = maxRetries;
        this.retryDelay = Duration.ofMinutes(retryDelayMinutes);
    }

    @Scheduled(fixedDelay = 60_000)
    public void run() {
        try {
            int enqueued = evaluationQueueService.enqueue(LocalDateTime.now());
            if (enqueued > 0) {
                log.info("평가 대기열에 올린 풀이 {}건", enqueued);
            }
            int requeued = evaluationQueueService.requeueFailed(LocalDateTime.now(), maxRetries, retryDelay);
            if (requeued > 0) {
                log.info("실패했던 평가 {}건을 한 번 더 대기열에 올렸습니다.", requeued);
            }
        } catch (RuntimeException e) {
            log.warn("평가 대기열에 올리지 못했습니다.", e);
        }

        List<Long> pendingIds = evaluationRepository.findIdsByStatus(EvaluationStatus.PENDING,
                PageRequest.of(0, batchSize));
        for (Long evaluationId : pendingIds) {
            if (!inFlight.add(evaluationId)) {
                continue;
            }
            try {
                executor.execute(() -> {
                    try {
                        companyEvaluationService.evaluate(evaluationId);
                    } finally {
                        inFlight.remove(evaluationId);
                    }
                });
            } catch (RuntimeException e) {
                inFlight.remove(evaluationId);
                log.warn("평가를 실행기에 넘기지 못했습니다. evaluationId={}", evaluationId, e);
            }
        }
    }
}
