package com.slop.orot.domain.statistics.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@ConditionalOnProperty(prefix = "statistics.recovery", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StatisticsRecoveryConfig {

    public static final String RECOVERY_EXECUTOR = "statisticsRecoveryExecutor";

    @Bean(RECOVERY_EXECUTOR)
    public ThreadPoolTaskExecutor statisticsRecoveryExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(0);
        executor.setThreadNamePrefix("statistics-recovery-");
        executor.setAwaitTerminationSeconds(10);
        return executor;
    }
}
