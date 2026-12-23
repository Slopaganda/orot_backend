package com.slop.orot.domain.statistics.integration;

import com.slop.orot.domain.evaluation.dto.EvaluationDetails;
import com.slop.orot.domain.evaluation.service.EvaluationWriter;
import com.slop.orot.domain.evaluation.support.EvaluationRetryPolicy;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.service.PracticeScoringService;
import com.slop.orot.domain.practice.support.PracticeHiddenValueMasker;
import com.slop.orot.domain.practice.support.PracticeScoreCalculator;
import com.slop.orot.domain.statistics.config.StatisticsExecutionConfig;
import com.slop.orot.domain.statistics.config.StatisticsRecoveryConfig;
import com.slop.orot.domain.statistics.controller.StatisticsController;
import com.slop.orot.domain.statistics.event.StatisticsCompletionListener;
import com.slop.orot.domain.statistics.service.CompetencyRefreshService;
import com.slop.orot.domain.statistics.service.StatisticsCompletionService;
import com.slop.orot.domain.statistics.service.StatisticsEvaluationReader;
import com.slop.orot.domain.statistics.service.StatisticsQueryService;
import com.slop.orot.domain.statistics.service.StatisticsRecoveryScheduler;
import com.slop.orot.domain.statistics.service.StatisticsRecoveryService;
import com.slop.orot.domain.statistics.support.CompetencyCalculator;
import com.slop.orot.domain.statistics.support.StatisticsTime;
import com.slop.orot.global.config.JpaConfig;
import com.slop.orot.global.config.SecurityConfig;
import com.slop.orot.global.exception.GlobalExceptionHandler;
import com.slop.orot.global.exception.SecurityExceptionHandler;
import com.slop.orot.global.jwt.JwtAuthenticationFilter;
import com.slop.orot.global.jwt.JwtProvider;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockServletContext;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 전용 PostgreSQL DB에서만 실행한다. 스키마는 기존 SQL로 미리 구성하며 JPA는 validate만 사용한다.
@EnabledIfEnvironmentVariable(named = "STATISTICS_IT_JDBC_URL", matches = "jdbc:postgresql:.*")
class StatisticsPostgresIntegrationTest {

    private static final LocalDateTime SUBMITTED = LocalDateTime.of(2026, 12, 23, 12, 0);
    private AnnotationConfigWebApplicationContext context;
    private DataSource dataSource;
    private JdbcTemplate jdbc;
    private List<Long> fields;

    @BeforeEach
    void setUp() {
        String url = System.getenv("STATISTICS_IT_JDBC_URL");
        URI uri = URI.create(url.substring("jdbc:".length()));
        assertThat(uri.getHost()).isIn("127.0.0.1", "localhost");
        assertThat(uri.getPath()).matches("/orot_statistics_it_[a-z0-9_]+");
        assertThat(uri.getQuery()).isNull();
        var source = new DriverManagerDataSource(url, System.getenv("STATISTICS_IT_DB_USER"),
                System.getenv("STATISTICS_IT_DB_PASSWORD"));
        dataSource = source;
        jdbc = new JdbcTemplate(source);
        assertThat(jdbc.queryForObject("select current_database()", String.class))
                .isEqualTo(uri.getPath().substring(1));
        // 위 전용 DB 이름·호스트 검증 이후에만 검증 자료를 초기화한다. 기존 orot_db는 허용하지 않는다.
        jdbc.execute("alter table tbl_competency_history drop constraint if exists statistics_it_reject_history");
        jdbc.execute("alter table tbl_competency drop constraint if exists statistics_it_reject_user");
        jdbc.execute("truncate table tbl_member, tbl_practice_problem restart identity cascade");
        fields = jdbc.queryForList("select field_id from tbl_field order by field_id", Long.class);
        assertThat(fields).hasSize(6);
        openContext("PT24H");
    }

    @AfterEach
    void close() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void 연습_통과가_커밋된_뒤_실제_DB와_인증된_조회_API에_반영된다() throws Exception {
        jdbc.update("insert into tbl_member(email,password,role) values ('id-offset@statistics.invalid','unused','ADMIN')");
        UserFixture user = user();
        assertThat(user.memberId()).isNotEqualTo(user.userId());
        PracticeFixture practice = practice(user, true);
        grade(practice, true);
        await(() -> competencyCount(user) == 1);
        assertScore(user, fields.getFirst(), 100, 3);
        assertThat(historyCount(user)).isEqualTo(1);

        client().perform(get("/api/users/me/statistics").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields.length()").value(6))
                .andExpect(jsonPath("$.fields[0].proficiencyScore").value(1.0))
                .andExpect(jsonPath("$.fields[0].interestScore").value(3))
                .andExpect(jsonPath("$.evaluationCounts.evaluatedCount").value(1));
        for (String period : List.of("WEEK", "MONTH")) {
            client().perform(get("/api/users/me/statistics/history").param("period", period)
                            .header(HttpHeaders.AUTHORIZATION, bearer(user)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.period").value(period))
                    .andExpect(jsonPath("$.comparison.length()").value(6))
                    .andExpect(jsonPath("$.points.length()").value(period.equals("WEEK") ? 7 : 6));
        }
        client().perform(get("/api/users/me/statistics")).andExpect(status().isUnauthorized());
    }

    @Test
    void 연습_정상_미통과도_관심도와_Lv1을_얻는다() throws Exception {
        UserFixture user = user();
        grade(practice(user, false), false);
        await(() -> competencyCount(user) == 1);
        assertScore(user, fields.getFirst(), 0, 3);
        client().perform(get("/api/users/me/statistics").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fields[0].level").value(1))
                .andExpect(jsonPath("$.evaluationCounts.passedCount").value(0));
    }

    @Test
    void 기업_통과_복수분야를_균등분배하고_평가수는_한번만_센다() throws Exception {
        UserFixture user = user();
        long evaluationId = companyEvaluation(user);
        context.getBean(EvaluationWriter.class).complete(evaluationId, true, "기업 검증 총평", "공개 검증 피드백",
                new EvaluationDetails(null, null, null), "integration-fixture");
        await(() -> competencyCount(user) == 2);
        assertScore(user, fields.get(0), 150, 3);
        assertScore(user, fields.get(1), 150, 3);
        client().perform(get("/api/users/me/statistics").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.evaluationCounts.companyCount").value(1));
    }

    @Test
    void 기업_정상_미통과는_두_분야에_관심도만_반영한다() throws InterruptedException {
        UserFixture user = user();
        context.getBean(EvaluationWriter.class).complete(companyEvaluation(user), false, "기업 총평", "공개 피드백",
                new EvaluationDetails(null, null, null), "integration-fixture");
        await(() -> competencyCount(user) == 2);
        assertScore(user, fields.get(0), 0, 3);
        assertScore(user, fields.get(1), 0, 3);
    }

    @Test
    void 부적합과_평가오류는_실제_복구_대상에서도_제외한다() {
        UserFixture user = user();
        context.getBean(EvaluationWriter.class).invalidate(companyEvaluation(user), "부적합",
                new EvaluationDetails(null, null, null), "integration-fixture");
        PracticeFixture practice = practice(user, false);
        context.getBean(PracticeScoringService.class).fail(practice.submissionId());
        assertThat(context.getBean(StatisticsRecoveryService.class).recover().attemptedUsers()).isZero();
        assertThat(competencyCount(user)).isZero();
    }

    @Test
    void 연습_평가_트랜잭션이_롤백되면_점수와_이벤트_후속처리가_남지_않는다() {
        UserFixture user = user();
        PracticeFixture practice = practice(user, true);
        transaction().executeWithoutResult(status -> {
            grade(practice, true);
            EntityManagerFactoryUtils.getTransactionalEntityManager(context.getBean(EntityManagerFactory.class)).flush();
            status.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("select status from tbl_practice_submission where practice_submission_id=?",
                String.class, practice.submissionId())).isEqualTo("EVALUATING");
        assertThat(jdbc.queryForObject("select count(*) from tbl_practice_score", Integer.class)).isZero();
        assertThat(competencyCount(user)).isZero();
        assertThat(historyCount(user)).isZero();
    }

    @Test
    void 기업_평가_롤백도_평가와_풀이와_통계를_함께_보존한다() {
        UserFixture user = user();
        long evaluationId = companyEvaluation(user);
        transaction().executeWithoutResult(status -> {
            context.getBean(EvaluationWriter.class).complete(evaluationId, true, "총평", "공개 피드백",
                    new EvaluationDetails(null, null, null), "integration-fixture");
            EntityManagerFactoryUtils.getTransactionalEntityManager(context.getBean(EntityManagerFactory.class)).flush();
            status.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("select status from tbl_evaluation where evaluation_id=?", String.class,
                evaluationId)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select s.status from tbl_submission s join tbl_evaluation e "
                + "on e.submission_id=s.submission_id where e.evaluation_id=?", String.class, evaluationId))
                .isEqualTo("EVALUATING");
        assertThat(competencyCount(user)).isZero();
    }

    @Test
    void 동시_최초갱신과_중복호출도_역량과_이력을_한번만_생성한다() throws Exception {
        UserFixture user = user();
        completedPractice(user);
        var start = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(6)) {
            var jobs = new ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 8; i++) {
                jobs.add(workers.submit(() -> {
                    start.await();
                    context.getBean(CompetencyRefreshService.class).refresh(user.userId());
                    return null;
                }));
            }
            start.countDown();
            for (var job : jobs) { job.get(15, TimeUnit.SECONDS); }
        }
        assertThat(competencyCount(user)).isEqualTo(1);
        assertThat(historyCount(user)).isEqualTo(1);
        assertScore(user, fields.getFirst(), 100, 3);
    }

    @Test
    void 서로_다른_평가가_동시에_완료돼도_최신_합계가_보존된다() throws Exception {
        UserFixture user = user();
        PracticeFixture first = practice(user, true);
        PracticeFixture second = practice(user, true);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> grade(first, true));
            var b = workers.submit(() -> grade(second, true));
            a.get(15, TimeUnit.SECONDS);
            b.get(15, TimeUnit.SECONDS);
        }
        await(() -> proficiency(user) == 200);
        assertScore(user, fields.getFirst(), 200, 5);
        assertThat(competencyCount(user)).isEqualTo(1);
        var scores = jdbc.queryForList("select h.proficiency_score from tbl_competency_history h join tbl_competency c "
                + "on c.competency_id=h.competency_id where c.user_id=? order by h.history_id", Integer.class, user.userId());
        assertThat(scores).isSorted().last().isEqualTo(200);
        assertThat(scores).doesNotHaveDuplicates();
    }

    @Test
    void 이력_저장_실패가_최초생성과_기존점수_변경을_실제로_롤백한다() {
        UserFixture user = user();
        completedPractice(user);
        rejectHistory();
        assertThatThrownBy(() -> context.getBean(CompetencyRefreshService.class).refresh(user.userId()))
                .satisfies(error -> assertThat(sqlState(error)).isEqualTo("23514"));
        assertThat(competencyCount(user)).isZero();
        assertThat(historyCount(user)).isZero();
        allowHistory();
        context.getBean(CompetencyRefreshService.class).refresh(user.userId());
        completedPractice(user);
        rejectHistory();
        assertThatThrownBy(() -> context.getBean(CompetencyRefreshService.class).refresh(user.userId()))
                .satisfies(error -> assertThat(sqlState(error)).isEqualTo("23514"));
        assertScore(user, fields.getFirst(), 100, 3);
        assertThat(historyCount(user)).isEqualTo(1);
        allowHistory();
        context.getBean(CompetencyRefreshService.class).refresh(user.userId());
        assertScore(user, fields.getFirst(), 200, 5);
        assertThat(historyCount(user)).isEqualTo(2);
    }

    @Test
    void 복구_중_한_사용자_실패는_격리하고_다음_순회에서_재시도한다() {
        UserFixture failed = user();
        UserFixture healthy = user();
        completedPractice(failed);
        completedPractice(healthy);
        jdbc.execute("alter table tbl_competency add constraint statistics_it_reject_user check (user_id <> "
                + failed.userId() + ") not valid");
        var first = context.getBean(StatisticsRecoveryService.class).recover();
        assertThat(first.attemptedUsers()).isEqualTo(2);
        assertThat(first.failedUsers()).isEqualTo(1);
        assertThat(competencyCount(failed)).isZero();
        assertThat(competencyCount(healthy)).isEqualTo(1);
        jdbc.execute("alter table tbl_competency drop constraint statistics_it_reject_user");
        var second = context.getBean(StatisticsRecoveryService.class).recover();
        assertThat(second.failedUsers()).isZero();
        assertThat(competencyCount(failed)).isEqualTo(1);
        assertThat(historyCount(healthy)).isEqualTo(1);
    }

    @Test
    void 이벤트_전달이_누락돼도_컨텍스트_재시작_시_저장된_평가로_복구한다() throws InterruptedException {
        UserFixture user = user();
        context.getBean(StatisticsExecutionConfig.REFRESH_EXECUTOR, ThreadPoolTaskExecutor.class).shutdown();
        grade(practice(user, true), true);
        assertThat(competencyCount(user)).isZero();
        context.close();
        openContext("PT24H");
        context.publishEvent(new ApplicationReadyEvent(new SpringApplication(), new String[0], context, Duration.ZERO));
        await(() -> competencyCount(user) == 1);
        assertScore(user, fields.getFirst(), 100, 3);
    }

    @Test
    void 실제_잠금_대기는_시간제한_후_롤백되고_잠금해제_후_재시도된다() throws Exception {
        context.close();
        openContext("PT24H", 1);
        UserFixture user = user();
        completedPractice(user);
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
                        context.getBean(CompetencyRefreshService.class).refresh(user.userId());
                        return (RuntimeException) null;
                    } catch (RuntimeException expected) {
                        return expected;
                    }
                });
                RuntimeException error = result.get(10, TimeUnit.SECONDS);
                assertThat(error).isNotNull();
                assertThat(sqlState(error)).isIn("57014", "55P03");
                assertThat(competencyCount(user)).isZero();
            } finally {
                lock.rollback();
                worker.shutdownNow();
                worker.awaitTermination(5, TimeUnit.SECONDS);
            }
        }
        context.getBean(CompetencyRefreshService.class).refresh(user.userId());
        assertThat(competencyCount(user)).isEqualTo(1);
    }

    @Test
    void 실제_스케줄러가_이벤트_없는_완료_평가도_주기적으로_발견한다() throws InterruptedException {
        context.close();
        openContext("PT0.2S");
        UserFixture user = user();
        completedPractice(user);
        await(() -> competencyCount(user) == 1);
        assertScore(user, fields.getFirst(), 100, 3);
    }

    private void openContext(String period) {
        openContext(period, 30);
    }

    private void openContext(String period, int timeoutSeconds) {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("statistics-it", Map.of(
                "statistics.recovery.interval-minutes", period,
                "statistics.recovery.batch-size", 1,
                "statistics.refresh.transaction-timeout-seconds", timeoutSeconds,
                "cors.allowed-origins", "http://localhost:5173")));
        context.register(Config.class);
        context.refresh();
    }

    private UserFixture user() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long member = jdbc.queryForObject("insert into tbl_member(email,password,role) values (?,?,'USER') returning member_id",
                Long.class, suffix + "@statistics.invalid", "unused-integration-password");
        long user = jdbc.queryForObject("insert into tbl_user(member_id,nickname) values (?,?) returning user_id",
                Long.class, member, "it_" + suffix);
        return new UserFixture(member, user);
    }

    private PracticeFixture practice(UserFixture user, boolean correctAnswer) {
        long problem = jdbc.queryForObject("""
                insert into tbl_practice_problem(field_id,difficulty,title,situation,requirement,intent,formula,
                    estimated_minutes,pass_score,status) values (?,'BEGINNER','통합 검증','상황','요구','의도','x=42',1,60,'PUBLISHED')
                returning practice_problem_id
                """, Long.class, fields.getFirst());
        long criteria = jdbc.queryForObject("insert into tbl_practice_criteria(practice_problem_id,item_type,item,expected_value,max_score) "
                + "values (?,'FIND','값을 찾았는가','42',100) returning practice_criteria_id", Long.class, problem);
        long submission = jdbc.queryForObject("insert into tbl_practice_submission(practice_problem_id,user_id,content,created_at) "
                + "values (?,?,?,?) returning practice_submission_id", Long.class, problem, user.userId(),
                correctAnswer ? "정답은 42입니다." : "정답을 찾지 못했습니다.", SUBMITTED);
        return new PracticeFixture(submission, criteria);
    }

    private void completedPractice(UserFixture user) {
        PracticeFixture practice = practice(user, true);
        jdbc.update("update tbl_practice_submission set status='DONE',total_score=100,passed=true,summary='검증 총평',evaluated_at=? "
                + "where practice_submission_id=?", SUBMITTED, practice.submissionId());
    }

    private long companyEvaluation(UserFixture user) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long member = jdbc.queryForObject("insert into tbl_member(email,password,role) values (?,?,'COMPANY') returning member_id",
                Long.class, suffix + "@company.invalid", "unused-integration-password");
        long company = jdbc.queryForObject("insert into tbl_company(member_id,company_name,business_number) values (?,?,?) returning company_id",
                Long.class, member, "검증 기업", String.format("%010d", member));
        long problem = jdbc.queryForObject("""
                insert into tbl_problem(company_id,title,situation,requirement,criteria,status,deadline_at)
                values (?,'검증 문제','상황','요구','기준','CLOSED',?) returning problem_id
                """, Long.class, company, SUBMITTED);
        for (Long field : fields.subList(0, 2)) {
            jdbc.update("insert into tbl_problem_field(problem_id,field_id) values (?,?)", problem, field);
        }
        long submission = jdbc.queryForObject("""
                insert into tbl_submission(problem_id,user_id,content,status,deadline_at,submitted_at)
                values (?,?,'검증 답안','EVALUATING',?,?) returning submission_id
                """, Long.class, problem, user.userId(), SUBMITTED, SUBMITTED);
        return jdbc.queryForObject("insert into tbl_evaluation(submission_id) values (?) returning evaluation_id", Long.class, submission);
    }

    private void grade(PracticeFixture fixture, boolean met) {
        context.getBean(PracticeScoringService.class).score(fixture.submissionId(),
                List.of(new PracticeJudgment(fixture.criteriaId(), met, null, "검증 근거")), "검증 총평");
    }

    private int competencyCount(UserFixture user) {
        return jdbc.queryForObject("select count(*) from tbl_competency where user_id=?", Integer.class, user.userId());
    }

    private int historyCount(UserFixture user) {
        return jdbc.queryForObject("select count(*) from tbl_competency_history h join tbl_competency c "
                + "on c.competency_id=h.competency_id where c.user_id=?", Integer.class, user.userId());
    }

    private int proficiency(UserFixture user) {
        return jdbc.queryForObject("select coalesce(sum(proficiency_score),0) from tbl_competency where user_id=?",
                Integer.class, user.userId());
    }

    private void assertScore(UserFixture user, long field, int proficiency, int interest) {
        Map<String, Object> row = jdbc.queryForMap("select proficiency_score, interest_score from tbl_competency where user_id=? and field_id=?",
                user.userId(), field);
        assertThat(row.get("proficiency_score")).isEqualTo(proficiency);
        assertThat(row.get("interest_score")).isEqualTo(interest);
    }

    private void rejectHistory() {
        jdbc.execute("alter table tbl_competency_history add constraint statistics_it_reject_history check (false) not valid");
    }

    private void allowHistory() {
        jdbc.execute("alter table tbl_competency_history drop constraint statistics_it_reject_history");
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
    }

    private MockMvc client() {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String bearer(UserFixture user) {
        return "Bearer " + context.getBean(JwtProvider.class).createAccessToken(user.memberId(), Role.USER);
    }

    private void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) { Thread.sleep(25); }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    private String sqlState(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) { return sql.getSQLState(); }
        }
        return null;
    }

    private record UserFixture(long memberId, long userId) { }
    private record PracticeFixture(long submissionId, long criteriaId) { }

    @TestConfiguration
    @EnableWebMvc
    @EnableWebSecurity
    @EnableTransactionManagement
    @EnableScheduling
    @EnableJpaRepositories(basePackages = {"com.slop.orot.domain.statistics.repository", "com.slop.orot.domain.user.repository",
            "com.slop.orot.domain.field.repository", "com.slop.orot.domain.practice.repository", "com.slop.orot.domain.evaluation.repository"})
    @Import({JpaConfig.class, StatisticsExecutionConfig.class, StatisticsRecoveryConfig.class,
            StatisticsCompletionListener.class, StatisticsCompletionService.class, CompetencyRefreshService.class,
            StatisticsEvaluationReader.class, CompetencyCalculator.class, StatisticsTime.class,
            StatisticsRecoveryService.class, StatisticsRecoveryScheduler.class, StatisticsQueryService.class,
            StatisticsController.class, PracticeScoringService.class, PracticeScoreCalculator.class,
            PracticeHiddenValueMasker.class, EvaluationWriter.class, SecurityConfig.class,
            JwtAuthenticationFilter.class, SecurityExceptionHandler.class, GlobalExceptionHandler.class})
    static class Config {
        @Bean DataSource dataSource() {
            return new DriverManagerDataSource(System.getenv("STATISTICS_IT_JDBC_URL"), System.getenv("STATISTICS_IT_DB_USER"),
                    System.getenv("STATISTICS_IT_DB_PASSWORD"));
        }

        @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(dataSource);
            factory.setPackagesToScan("com.slop.orot.domain");
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "validate", "hibernate.show_sql", false,
                    "hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl"));
            return factory;
        }

        @Bean PlatformTransactionManager transactionManager(EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }

        @Bean JsonMapper jsonMapper() { return JsonMapper.builder().build(); }

        @Bean EvaluationRetryPolicy retryPolicy() {
            return new EvaluationRetryPolicy(List.of(2, 2, 1), List.of(20, 60), 2);
        }

        @Bean JwtProvider jwtProvider() {
            String testKey = Base64.getEncoder().encodeToString(
                    "statistics-integration-only-key-with-enough-bytes".getBytes(StandardCharsets.UTF_8));
            return new JwtProvider(testKey, 60000L, 120000L);
        }
    }
}
