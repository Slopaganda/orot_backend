package com.slop.orot.domain.statistics.event;

import com.slop.orot.domain.statistics.config.StatisticsExecutionConfig;
import com.slop.orot.domain.statistics.service.StatisticsCompletionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
public class StatisticsCompletionListener {

    private final StatisticsCompletionService completionService;
    private final TaskExecutor executor;

    public StatisticsCompletionListener(StatisticsCompletionService completionService,
                                        @Qualifier(StatisticsExecutionConfig.REFRESH_EXECUTOR) TaskExecutor executor) {
        this.completionService = completionService;
        this.executor = executor;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPracticeCompleted(PracticeEvaluationCompletedEvent event) {
        submit("practice", event.practiceSubmissionId(), () -> completionService.refreshPractice(event.practiceSubmissionId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCompanyCompleted(CompanyEvaluationCompletedEvent event) {
        submit("company", event.evaluationId(), () -> completionService.refreshCompany(event.evaluationId()));
    }

    // @Async는 작업 전달 자체의 거절 예외를 평가 호출자에게 전파할 수 있어 직접 실행기에 넘긴다.
    private void submit(String sourceType, Long sourceId, Runnable work) {
        try {
            executor.execute(() -> {
                try {
                    work.run();
                } catch (RuntimeException e) {
                    log.warn("평가 완료 후 통계를 반영하지 못했습니다. 복구 대상입니다. sourceType={}, sourceId={}",
                            sourceType, sourceId, e);
                }
            });
        } catch (RuntimeException e) {
            log.warn("통계 작업을 실행기에 넘기지 못했습니다. 복구 대상입니다. sourceType={}, sourceId={}",
                    sourceType, sourceId, e);
        }
    }
}
