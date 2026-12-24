package com.slop.orot.domain.statistics.integration;

import com.slop.orot.domain.evaluation.dto.EvaluationDetails;
import com.slop.orot.domain.evaluation.service.EvaluationWriter;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.service.PracticeScoringService;
import com.slop.orot.domain.statistics.config.StatisticsExecutionConfig;
import com.slop.orot.domain.statistics.integration.StatisticsPostgresFixtures.PracticeFixture;
import com.slop.orot.domain.statistics.integration.StatisticsPostgresFixtures.UserFixture;
import com.slop.orot.domain.statistics.service.CompetencyRefreshService;
import com.slop.orot.domain.statistics.service.StatisticsRecoveryService;
import com.slop.orot.global.jwt.JwtProvider;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "STATISTICS_IT_JDBC_URL", matches = "jdbc:postgresql:.*")
class StatisticsPostgresIntegrationTest extends StatisticsPostgresTestSupport {

    @Autowired private PracticeScoringService scoringService;
    @Autowired private EvaluationWriter evaluationWriter;
    @Autowired private CompetencyRefreshService refreshService;
    @Autowired private StatisticsRecoveryService recoveryService;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JwtProvider jwtProvider;
    @Autowired @Qualifier(StatisticsExecutionConfig.REFRESH_EXECUTOR)
    private ThreadPoolTaskExecutor executor;

    private StatisticsPostgresFixtures fixtures;

    @BeforeEach
    void setUp() {
        fixtures = new StatisticsPostgresFixtures(dataSource);
        fixtures.reset();
    }

    @Test
    void 연습_통과가_커밋된_뒤_실제_DB와_인증된_조회_API에_반영된다() throws Exception {
        jdbc.update("insert into tbl_member(email,password,role) values ('id-offset@statistics.invalid','unused','ADMIN')");
        UserFixture user = fixtures.user();
        assertThat(user.memberId()).isNotEqualTo(user.userId());
        PracticeFixture practice = fixtures.practice(user, true);
        grade(practice, true);
        waitUntil(() -> fixtures.competencyCount(user) == 1);
        fixtures.assertScore(user, fixtures.fields.getFirst(), 100, 3);
        assertThat(fixtures.historyCount(user)).isEqualTo(1);

        mockMvc.perform(get("/api/users/me/statistics").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields.length()").value(6))
                .andExpect(jsonPath("$.fields[0].proficiencyScore").value(1.0))
                .andExpect(jsonPath("$.fields[0].interestScore").value(3))
                .andExpect(jsonPath("$.evaluationCounts.evaluatedCount").value(1));
        for (String period : List.of("WEEK", "MONTH")) {
            mockMvc.perform(get("/api/users/me/statistics/history").param("period", period)
                            .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.period").value(period))
                    .andExpect(jsonPath("$.comparison.length()").value(6))
                    .andExpect(jsonPath("$.points.length()").value(period.equals("WEEK") ? 7 : 6));
        }
        mockMvc.perform(get("/api/users/me/statistics")).andExpect(status().isUnauthorized());
    }

    @Test
    void 연습_정상_미통과도_관심도와_Lv1을_얻는다() throws Exception {
        UserFixture user = fixtures.user();
        grade(fixtures.practice(user, false), false);
        waitUntil(() -> fixtures.competencyCount(user) == 1);
        fixtures.assertScore(user, fixtures.fields.getFirst(), 0, 3);
        mockMvc.perform(get("/api/users/me/statistics").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fields[0].level").value(1))
                .andExpect(jsonPath("$.evaluationCounts.passedCount").value(0));
    }

    @Test
    void 기업_통과_복수분야를_균등분배하고_평가수는_한번만_센다() throws Exception {
        UserFixture user = fixtures.user();
        long evaluationId = fixtures.companyEvaluation(user);
        evaluationWriter.complete(evaluationId, true, "기업 검증 총평", "공개 검증 피드백",
                new EvaluationDetails(null, null, null), "integration-fixture");
        waitUntil(() -> fixtures.competencyCount(user) == 2);
        fixtures.assertScore(user, fixtures.fields.get(0), 150, 3);
        fixtures.assertScore(user, fixtures.fields.get(1), 150, 3);
        mockMvc.perform(get("/api/users/me/statistics").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.evaluationCounts.companyCount").value(1));
    }

    @Test
    void 기업_정상_미통과는_두_분야에_관심도만_반영한다() {
        UserFixture user = fixtures.user();
        evaluationWriter.complete(fixtures.companyEvaluation(user), false, "기업 총평", "공개 피드백",
                new EvaluationDetails(null, null, null), "integration-fixture");
        waitUntil(() -> fixtures.competencyCount(user) == 2);
        fixtures.assertScore(user, fixtures.fields.get(0), 0, 3);
        fixtures.assertScore(user, fixtures.fields.get(1), 0, 3);
    }

    @Test
    void 부적합과_평가오류는_실제_복구_대상에서도_제외한다() {
        UserFixture user = fixtures.user();
        evaluationWriter.invalidate(fixtures.companyEvaluation(user), "부적합",
                new EvaluationDetails(null, null, null), "integration-fixture");
        PracticeFixture practice = fixtures.practice(user, false);
        scoringService.fail(practice.submissionId());
        assertThat(recoveryService.recover().attemptedUsers()).isZero();
        assertThat(fixtures.competencyCount(user)).isZero();
    }

    @Test
    void 연습_평가_트랜잭션이_롤백되면_점수와_이벤트_후속처리가_남지_않는다() {
        UserFixture user = fixtures.user();
        PracticeFixture practice = fixtures.practice(user, true);
        transaction().executeWithoutResult(status -> {
            grade(practice, true);
            EntityManagerFactoryUtils.getTransactionalEntityManager(entityManagerFactory).flush();
            status.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("select status from tbl_practice_submission where practice_submission_id=?",
                String.class, practice.submissionId())).isEqualTo("EVALUATING");
        assertThat(jdbc.queryForObject("select count(*) from tbl_practice_score", Integer.class)).isZero();
        assertThat(fixtures.competencyCount(user)).isZero();
        assertThat(fixtures.historyCount(user)).isZero();
    }

    @Test
    void 기업_평가_롤백도_평가와_풀이와_통계를_함께_보존한다() {
        UserFixture user = fixtures.user();
        long evaluationId = fixtures.companyEvaluation(user);
        transaction().executeWithoutResult(status -> {
            evaluationWriter.complete(evaluationId, true, "총평", "공개 피드백",
                    new EvaluationDetails(null, null, null), "integration-fixture");
            EntityManagerFactoryUtils.getTransactionalEntityManager(entityManagerFactory).flush();
            status.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("select status from tbl_evaluation where evaluation_id=?", String.class,
                evaluationId)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select s.status from tbl_submission s join tbl_evaluation e "
                + "on e.submission_id=s.submission_id where e.evaluation_id=?", String.class, evaluationId))
                .isEqualTo("EVALUATING");
        assertThat(fixtures.competencyCount(user)).isZero();
    }

    @Test
    void 동시_최초갱신과_중복호출도_역량과_이력을_한번만_생성한다() throws Exception {
        UserFixture user = fixtures.user();
        fixtures.completedPractice(user);
        var start = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(6)) {
            var jobs = new ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 8; i++) {
                jobs.add(workers.submit(() -> {
                    start.await();
                    refreshService.refresh(user.userId());
                    return null;
                }));
            }
            start.countDown();
            for (var job : jobs) { job.get(15, TimeUnit.SECONDS); }
        }
        assertThat(fixtures.competencyCount(user)).isEqualTo(1);
        assertThat(fixtures.historyCount(user)).isEqualTo(1);
        fixtures.assertScore(user, fixtures.fields.getFirst(), 100, 3);
    }

    @Test
    void 서로_다른_평가가_동시에_완료돼도_최신_합계가_보존된다() throws Exception {
        UserFixture user = fixtures.user();
        PracticeFixture first = fixtures.practice(user, true);
        PracticeFixture second = fixtures.practice(user, true);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> grade(first, true));
            var b = workers.submit(() -> grade(second, true));
            a.get(15, TimeUnit.SECONDS);
            b.get(15, TimeUnit.SECONDS);
        }
        waitUntil(() -> fixtures.proficiency(user) == 200);
        fixtures.assertScore(user, fixtures.fields.getFirst(), 200, 5);
        assertThat(fixtures.competencyCount(user)).isEqualTo(1);
        var scores = jdbc.queryForList("select h.proficiency_score from tbl_competency_history h join tbl_competency c "
                + "on c.competency_id=h.competency_id where c.user_id=? order by h.history_id", Integer.class, user.userId());
        assertThat(scores).isSorted().last().isEqualTo(200);
        assertThat(scores).doesNotHaveDuplicates();
    }

    @Test
    void 이력_저장_실패가_최초생성과_기존점수_변경을_실제로_롤백한다() {
        UserFixture user = fixtures.user();
        fixtures.completedPractice(user);
        fixtures.rejectHistory();
        assertThatThrownBy(() -> refreshService.refresh(user.userId()))
                .satisfies(error -> assertThat(sqlState(error)).isEqualTo("23514"));
        assertThat(fixtures.competencyCount(user)).isZero();
        assertThat(fixtures.historyCount(user)).isZero();
        fixtures.allowHistory();
        refreshService.refresh(user.userId());
        fixtures.completedPractice(user);
        fixtures.rejectHistory();
        assertThatThrownBy(() -> refreshService.refresh(user.userId()))
                .satisfies(error -> assertThat(sqlState(error)).isEqualTo("23514"));
        fixtures.assertScore(user, fixtures.fields.getFirst(), 100, 3);
        assertThat(fixtures.historyCount(user)).isEqualTo(1);
        fixtures.allowHistory();
        refreshService.refresh(user.userId());
        fixtures.assertScore(user, fixtures.fields.getFirst(), 200, 5);
        assertThat(fixtures.historyCount(user)).isEqualTo(2);
    }

    @Test
    void 복구_중_한_사용자_실패는_격리하고_다음_순회에서_재시도한다() {
        UserFixture failed = fixtures.user();
        UserFixture healthy = fixtures.user();
        fixtures.completedPractice(failed);
        fixtures.completedPractice(healthy);
        jdbc.execute("alter table tbl_competency add constraint statistics_it_reject_user check (user_id <> "
                + failed.userId() + ") not valid");
        var first = recoveryService.recover();
        assertThat(first.attemptedUsers()).isEqualTo(2);
        assertThat(first.failedUsers()).isEqualTo(1);
        assertThat(fixtures.competencyCount(failed)).isZero();
        assertThat(fixtures.competencyCount(healthy)).isEqualTo(1);
        jdbc.execute("alter table tbl_competency drop constraint statistics_it_reject_user");
        var second = recoveryService.recover();
        assertThat(second.failedUsers()).isZero();
        assertThat(fixtures.competencyCount(failed)).isEqualTo(1);
        assertThat(fixtures.historyCount(healthy)).isEqualTo(1);
    }

    @Test
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void 이벤트_전달이_거절돼도_평가를_보존하고_복구한다() {
        UserFixture user = fixtures.user();
        executor.shutdown();
        grade(fixtures.practice(user, true), true);
        assertThat(fixtures.competencyCount(user)).isZero();
        recoveryService.recover();
        waitUntil(() -> fixtures.competencyCount(user) == 1);
        fixtures.assertScore(user, fixtures.fields.getFirst(), 100, 3);
    }

    @Test
    void 실제_잠금_대기는_시간제한_후_롤백되고_잠금해제_후_재시도된다() throws Exception {
        UserFixture user = fixtures.user();
        fixtures.completedPractice(user);
        try (var lock = dataSource.getConnection()) {
            var worker = Executors.newSingleThreadExecutor();
            try {
                lock.setAutoCommit(false);
                try (var statement = lock.prepareStatement("select user_id from tbl_user where user_id=? for update")) {
                    statement.setLong(1, user.userId());
                    statement.executeQuery().close();
                }
                var result = worker.submit(() -> {
                    try {
                        refreshService.refresh(user.userId());
                        return (RuntimeException) null;
                    } catch (RuntimeException expected) {
                        return expected;
                    }
                });
                RuntimeException error = result.get(10, TimeUnit.SECONDS);
                assertThat(error).isNotNull();
                assertThat(sqlState(error)).isIn("57014", "55P03");
                assertThat(fixtures.competencyCount(user)).isZero();
            } finally {
                lock.rollback();
                worker.shutdownNow();
                worker.awaitTermination(5, TimeUnit.SECONDS);
            }
        }
        refreshService.refresh(user.userId());
        assertThat(fixtures.competencyCount(user)).isEqualTo(1);
    }

    private void grade(PracticeFixture fixture, boolean met) {
        scoringService.score(fixture.submissionId(),
                List.of(new PracticeJudgment(fixture.criteriaId(), met, null, "검증 근거")), "검증 총평");
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private String bearer(UserFixture user) {
        return "Bearer " + jwtProvider.createAccessToken(user.memberId(), Role.USER);
    }
}
