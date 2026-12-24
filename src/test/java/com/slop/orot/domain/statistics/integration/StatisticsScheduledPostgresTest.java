package com.slop.orot.domain.statistics.integration;

import com.slop.orot.domain.statistics.config.StatisticsRecoveryConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;

@EnabledIfEnvironmentVariable(named = "STATISTICS_IT_JDBC_URL", matches = "jdbc:postgresql:.*")
@TestPropertySource(properties = {
        "statistics.recovery.enabled=true",
        "statistics.recovery.interval-minutes=PT0.2S"
})
class StatisticsScheduledPostgresTest extends StatisticsPostgresTestSupport {

    @Autowired @Qualifier(StatisticsRecoveryConfig.RECOVERY_EXECUTOR)
    private ThreadPoolTaskExecutor recoveryExecutor;

    @BeforeAll
    static void cleanDatabase() {
        StatisticsPostgresFixtures.connect().reset();
    }

    @Test
    void 주기_실행이_이벤트_없는_평가도_발견한다() {
        // 단일 스레드·대기열 없는 실행기에 작업이 들어가면 시작 복구는 이미 끝난 상태다.
        await().atMost(Duration.ofSeconds(15)).ignoreException(TaskRejectedException.class)
                .until(() -> recoveryExecutor.submit(() -> true).get(1, TimeUnit.SECONDS));
        var fixtures = new StatisticsPostgresFixtures(dataSource);
        var user = fixtures.user();
        fixtures.completedPractice(user);
        waitUntil(() -> fixtures.competencyCount(user) == 1);
        fixtures.assertScore(user, fixtures.fields.getFirst(), 100, 3);
    }
}
