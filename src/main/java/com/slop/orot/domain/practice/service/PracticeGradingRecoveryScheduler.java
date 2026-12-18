package com.slop.orot.domain.practice.service;

import com.slop.orot.global.config.AsyncConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 평가 중(EVALUATING)에 오래 멈춰 있는 연습 풀이를 몇 분마다 찾아 다시 채점한다.
 * 채점 실패를 DB에 기록하지 못한 풀이처럼, 서버가 켜져 있는 동안 멈춘 풀이를 재시작 없이 되살린다.
 * 채점은 채점 전용 스레드에서 돌아서 스케줄러 스레드(문제 자동 마감과 같이 씀)를 오래 막지 않는다.
 * 서버가 한 대일 때만 맞다. 여러 대면 다른 서버가 채점하고 있는 풀이도 함께 집는다.
 * */
@Slf4j
@Component
public class PracticeGradingRecoveryScheduler {

    private final PracticeGradingService practiceGradingService;
    private final TaskExecutor executor;
    private final Duration stuckAfter;
    // 앞서 넘긴 복구가 아직 끝나지 않았는지. 끝나기 전에는 새 복구를 넘기지 않아 채점 줄에 복구가 쌓이지 않는다.
    private final AtomicBoolean recovering = new AtomicBoolean(false);

    public PracticeGradingRecoveryScheduler(
            PracticeGradingService practiceGradingService,
            @Qualifier(AsyncConfig.PRACTICE_GRADING_EXECUTOR) TaskExecutor executor,
            @Value("${practice.grading.recovery.stuck-after-minutes}") long stuckAfterMinutes
            ) {
        this.practiceGradingService = practiceGradingService;
        this.executor = executor;
        this.stuckAfter = Duration.ofMinutes(stuckAfterMinutes);
    }

    /**
     * 정해진 간격마다 멈춘 풀이의 복구를 채점 전용 스레드에 넘긴다.
     * 서버가 켜진 직후에는 시작 복구(PracticeGradingListener)가 돌기 때문에 첫 실행은 한 간격 뒤에 한다.
     * */
    @Scheduled(
            initialDelayString = "${practice.grading.recovery.interval-minutes}",
            fixedDelayString = "${practice.grading.recovery.interval-minutes}",
            timeUnit = TimeUnit.MINUTES)
    public void run() {
        if (!recovering.compareAndSet(false, true)) {
            return;
        }

        try {
            executor.execute(this::recover);
        } catch (RuntimeException e) {
            recovering.set(false);
            log.warn("멈춘 연습 풀이의 복구를 채점 스레드에 넘기지 못했습니다.", e);
        }
    }

    private void recover() {
        try {
            practiceGradingService.recoverStuck(LocalDateTime.now().minus(stuckAfter));
        } catch (RuntimeException e) {
            log.warn("멈춘 연습 풀이를 복구하지 못했습니다. 다음 차례에 다시 합니다.", e);
        } finally {
            recovering.set(false);
        }
    }
}
