package com.slop.orot.domain.statistics.integration;

import com.slop.orot.domain.evaluation.service.EvaluationScheduler;
import com.slop.orot.domain.practice.service.PracticeGradingRecoveryScheduler;
import com.slop.orot.domain.problem.service.ProblemCloseScheduler;
import com.slop.orot.domain.submission.service.SubmissionExpireScheduler;
import com.slop.orot.domain.village.service.PointRewardRecoveryScheduler;
import com.slop.orot.infra.ai.LlmClient;
import com.slop.orot.infra.ai_external.StructuredChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.net.URI;
import java.sql.SQLException;
import java.time.Duration;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestPropertySource(properties = {
        "spring.config.import=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.ai.model.chat=none",
        "spring.ai.openai.api-key=integration-test-only",
        "llm.api-key=integration-test-only",
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0wMTIzNDU2Nzg5",
        "practice.grading.resume-on-startup=false",
        "statistics.recovery.enabled=false",
        "statistics.recovery.interval-minutes=PT24H",
        "statistics.recovery.batch-size=1",
        "statistics.refresh.transaction-timeout-seconds=1"
})
abstract class StatisticsPostgresTestSupport {

    @Autowired protected DataSource dataSource;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected MockMvc mockMvc;

    // 평가 저장 이후의 통계 흐름을 확인하므로 외부 호출과 다른 도메인의 예약 작업은 대체한다.
    @MockitoBean private LlmClient llmClient;
    @MockitoBean private StructuredChatClient structuredChatClient;
    @MockitoBean private EvaluationScheduler evaluationScheduler;
    @MockitoBean private PracticeGradingRecoveryScheduler practiceRecovery;
    @MockitoBean private PointRewardRecoveryScheduler pointRecovery;
    @MockitoBean private ProblemCloseScheduler problemCloseScheduler;
    @MockitoBean private SubmissionExpireScheduler submissionExpireScheduler;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        String url = testUrl();
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.datasource.username", () -> System.getenv("STATISTICS_IT_DB_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("STATISTICS_IT_DB_PASSWORD"));
    }

    // 운영 DB나 기존 로컬 DB가 연결되기 전에 전용 검증 DB 주소인지 확인한다.
    static String testUrl() {
        String url = System.getenv("STATISTICS_IT_JDBC_URL");
        URI uri = URI.create(url.substring("jdbc:".length()));
        assertThat(uri.getHost()).isIn("127.0.0.1", "localhost");
        assertThat(uri.getPath()).matches("/orot_statistics_it_[a-z0-9_]+");
        assertThat(uri.getQuery()).isNull();
        return url;
    }

    protected static void waitUntil(BooleanSupplier condition) {
        await().atMost(Duration.ofSeconds(15)).until(condition::getAsBoolean);
    }

    protected static String sqlState(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) { return sql.getSQLState(); }
        }
        return null;
    }
}
