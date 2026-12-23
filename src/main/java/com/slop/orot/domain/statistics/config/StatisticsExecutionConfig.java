package com.slop.orot.domain.statistics.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.util.Assert;

@Configuration
public class StatisticsExecutionConfig {

    public static final String REFRESH_EXECUTOR = "statisticsRefreshExecutor";

    @Bean(REFRESH_EXECUTOR)
    public ThreadPoolTaskExecutor statisticsRefreshExecutor(
            @Value("${statistics.refresh.concurrency:2}") int concurrency,
            @Value("${statistics.refresh.queue-capacity:200}") int queueCapacity) {
        Assert.isTrue(concurrency > 0, "통계 동시 실행 수는 1 이상이어야 합니다.");
        Assert.isTrue(queueCapacity >= 0, "통계 대기열 크기는 0 이상이어야 합니다.");
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(concurrency);
        executor.setMaxPoolSize(concurrency);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("statistics-refresh-");
        // 기본 AbortPolicy를 유지한다. 포화 시 평가 스레드에서 통계 작업을 대신 실행하지 않는다.
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        return executor;
    }
}
