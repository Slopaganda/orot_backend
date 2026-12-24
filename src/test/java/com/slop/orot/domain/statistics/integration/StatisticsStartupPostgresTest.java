package com.slop.orot.domain.statistics.integration;

import com.slop.orot.domain.statistics.integration.StatisticsPostgresFixtures.UserFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.TestPropertySource;

@EnabledIfEnvironmentVariable(named = "STATISTICS_IT_JDBC_URL", matches = "jdbc:postgresql:.*")
@TestPropertySource(properties = "statistics.recovery.enabled=true")
class StatisticsStartupPostgresTest extends StatisticsPostgresTestSupport {

    private static UserFixture user;

    @BeforeAll
    static void prepareMissedEvaluation() {
        var fixtures = StatisticsPostgresFixtures.connect();
        fixtures.reset();
        user = fixtures.user();
        fixtures.completedPractice(user);
    }

    @Test
    void 서버_시작_이벤트가_이전에_누락된_평가를_복구한다() {
        var fixtures = new StatisticsPostgresFixtures(dataSource);
        waitUntil(() -> fixtures.competencyCount(user) == 1);
        fixtures.assertScore(user, fixtures.fields.getFirst(), 100, 3);
    }
}
