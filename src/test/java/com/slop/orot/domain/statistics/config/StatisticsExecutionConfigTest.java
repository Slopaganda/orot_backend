package com.slop.orot.domain.statistics.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskRejectedException;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatisticsExecutionConfigTest {

    @Test
    void 포화된_실행기는_호출자에게_일을_시키지_않고_거절한다() throws InterruptedException {
        var executor = new StatisticsExecutionConfig().statisticsRefreshExecutor(1, 1);
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        executor.initialize();
        try {
            executor.execute(() -> {
                started.countDown();
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            executor.execute(() -> { });
            assertThatThrownBy(() -> executor.execute(() -> { })).isInstanceOf(TaskRejectedException.class);
        } finally {
            release.countDown();
            executor.shutdown();
        }
    }
}
