package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.config.StatisticsRecoveryConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "statistics.recovery", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StatisticsRecoveryScheduler {

    private final StatisticsRecoveryService recoveryService;
    private final TaskExecutor executor;
    // 같은 프로세스의 중복 순회만 줄인다. 점수의 중복 방지는 DB 사용자 잠금과 재집계가 담당한다.
    private final AtomicBoolean recovering = new AtomicBoolean();

    public StatisticsRecoveryScheduler(StatisticsRecoveryService recoveryService,
                                       @Qualifier(StatisticsRecoveryConfig.RECOVERY_EXECUTOR) TaskExecutor executor) {
        this.recoveryService = recoveryService;
        this.executor = executor;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        run();
    }

    @Scheduled(initialDelayString = "${statistics.recovery.interval-minutes:10}",
            fixedDelayString = "${statistics.recovery.interval-minutes:10}", timeUnit = TimeUnit.MINUTES)
    public void run() {
        if (!recovering.compareAndSet(false, true)) {
            return;
        }
        try {
            executor.execute(this::recover);
        } catch (RuntimeException e) {
            recovering.set(false);
            log.warn("통계 복구를 실행기에 넘기지 못했습니다. 다음 주기에 다시 시도합니다.", e);
        }
    }

    private void recover() {
        try {
            var result = recoveryService.recover();
            log.info("통계 복구 순회를 마쳤습니다. attemptedUsers={}, failedUsers={}, completed={}",
                    result.attemptedUsers(), result.failedUsers(), result.completed());
        } catch (RuntimeException e) {
            log.warn("통계 복구 순회를 완료하지 못했습니다. 다음 주기에 처음부터 확인합니다.", e);
        } finally {
            recovering.set(false);
        }
    }
}
