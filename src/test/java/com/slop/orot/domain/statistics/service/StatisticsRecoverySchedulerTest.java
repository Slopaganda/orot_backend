package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.config.StatisticsRecoveryConfig;
import com.slop.orot.domain.statistics.support.StatisticsRecoveryResult;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class StatisticsRecoverySchedulerTest {

    private final StatisticsRecoveryService service = mock(StatisticsRecoveryService.class);
    private final Queue<Runnable> tasks = new ArrayDeque<>();
    private boolean reject;
    private final TaskExecutor executor = task -> {
        if (reject) {
            throw new TaskRejectedException("복구 실행기 종료");
        }
        tasks.add(task);
    };
    private final StatisticsRecoveryScheduler scheduler = new StatisticsRecoveryScheduler(service, executor);

    @Test
    void 시작_복구와_주기_복구가_겹쳐도_한번만_전달하고_스케줄러에서_직접_처리하지_않는다() {
        given(service.recover()).willReturn(new StatisticsRecoveryResult(1, 0, true));
        scheduler.onApplicationReady();
        scheduler.run();
        assertThat(tasks).hasSize(1);
        verifyNoInteractions(service);
        tasks.remove().run();
        scheduler.run();
        assertThat(tasks).hasSize(1);
        verify(service).recover();
    }

    @Test
    void 작업_전달이_거절돼도_다음_실행에서_다시_전달한다() {
        reject = true;
        assertThatNoException().isThrownBy(scheduler::run);
        assertThat(tasks).isEmpty();
        reject = false;
        scheduler.run();
        assertThat(tasks).hasSize(1);
    }

    @Test
    void 순회_실패_후에도_다음_순회를_실행할_수_있다() {
        given(service.recover()).willThrow(new IllegalStateException("DB 연결 실패"))
                .willReturn(new StatisticsRecoveryResult(0, 0, true));
        scheduler.run();
        assertThatNoException().isThrownBy(() -> tasks.remove().run());
        scheduler.run();
        tasks.remove().run();
        verify(service, times(2)).recover();
    }

    @Test
    void 비활성화하면_시작_복구와_주기_복구_빈이_등록되지_않는다() {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                    Map.of("statistics.recovery.enabled", false)));
            context.register(StatisticsRecoveryConfig.class, StatisticsRecoveryScheduler.class);
            context.refresh();
            assertThat(context.getBeansOfType(StatisticsRecoveryScheduler.class)).isEmpty();
            assertThat(context.containsBean(StatisticsRecoveryConfig.RECOVERY_EXECUTOR)).isFalse();
        }
    }
}
