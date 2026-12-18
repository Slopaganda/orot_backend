package com.slop.orot.domain.practice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PracticeGradingRecoverySchedulerTest {

    private static final long STUCK_AFTER_MINUTES = 10;

    @Mock
    private PracticeGradingService practiceGradingService;

    // 넘겨받은 일을 바로 돌리지 않고 모아 둔다. 채점 줄에서 기다리는 상황을 흉내 낸다.
    private final List<Runnable> queue = new ArrayList<>();

    private PracticeGradingRecoveryScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new PracticeGradingRecoveryScheduler(practiceGradingService, queue::add, STUCK_AFTER_MINUTES);
    }

    @Test
    @DisplayName("복구는 채점 스레드에서 돌고, 기준 시간보다 먼저 제출된 풀이만 찾게 한다")
    void run_recoversOnExecutor() {
        scheduler.run();
        verifyNoInteractions(practiceGradingService);

        LocalDateTime before = LocalDateTime.now().minusMinutes(STUCK_AFTER_MINUTES);
        queue.removeFirst().run();
        LocalDateTime after = LocalDateTime.now().minusMinutes(STUCK_AFTER_MINUTES);

        ArgumentCaptor<LocalDateTime> submittedBefore = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(practiceGradingService).recoverStuck(submittedBefore.capture());
        assertThat(submittedBefore.getValue()).isBetween(before, after);
    }

    @Test
    @DisplayName("앞선 복구가 끝나지 않았으면 새로 넘기지 않고, 끝나면 다시 넘긴다")
    void run_previousNotFinished_skips() {
        scheduler.run();
        scheduler.run();
        assertThat(queue).hasSize(1);

        queue.removeFirst().run();
        scheduler.run();
        assertThat(queue).hasSize(1);
    }

    @Test
    @DisplayName("복구가 예외로 끝나도 다음 차례에 다시 한다")
    void run_recoverFails_runsAgain() {
        willThrow(new IllegalStateException("DB 연결 실패")).given(practiceGradingService).recoverStuck(any());

        scheduler.run();
        queue.removeFirst().run();
        scheduler.run();
        queue.removeFirst().run();

        verify(practiceGradingService, times(2)).recoverStuck(any());
    }

    @Test
    @DisplayName("채점 스레드가 일을 받지 않아도 다음 차례에 다시 넘긴다")
    void run_rejected_triesAgain() {
        List<Runnable> attempts = new ArrayList<>();
        TaskExecutor rejecting = task -> {
            attempts.add(task);
            throw new TaskRejectedException("종료 중");
        };
        scheduler = new PracticeGradingRecoveryScheduler(practiceGradingService, rejecting, STUCK_AFTER_MINUTES);

        scheduler.run();
        scheduler.run();

        assertThat(attempts).hasSize(2);
    }
}
