package com.slop.orot.domain.statistics.integration;

import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.statistics.integration.StatisticsPostgresFixtures.UserFixture;
import com.slop.orot.domain.statistics.service.CompetencyRefreshService;
import com.slop.orot.domain.statistics.service.GrowthSummaryService;
import com.slop.orot.domain.statistics.service.StatisticsQueryService;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.global.jwt.JwtProvider;
import com.slop.orot.infra.ai.LlmClient;
import com.slop.orot.infra.ai.LlmException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named = "STATISTICS_IT_JDBC_URL", matches = "jdbc:postgresql:.*")
class GrowthSummaryPostgresTest extends StatisticsPostgresTestSupport {

    private static final String URL = "/api/users/me/statistics/growth-summary";
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    @Autowired private GrowthSummaryService service;
    @Autowired private CompetencyRefreshService refreshService;
    @Autowired private JwtProvider jwt;
    @Autowired private LlmClient llm;
    @MockitoSpyBean private StatisticsQueryService statistics;
    @Autowired private StringRedisTemplate redis;

    private StatisticsPostgresFixtures fixtures;
    private UserFixture user;

    @BeforeEach
    void setUp() {
        fixtures = new StatisticsPostgresFixtures(dataSource);
        fixtures.reset();
        user = fixtures.user();
        when(llm.complete(anyString(), anyString(), anyMap(), anyInt(), any(Duration.class)))
                .thenReturn("{\"summary\":\"## 강점\\n꾸준한 문제 풀이가 강점이에요.\"}");
    }

    @Test
    void 미평가_조회는_요약을_생성하지_않고_필요_횟수를_안내한다() throws Exception {
        mockMvc.perform(get(URL).header("Authorization", bearer(user)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.summary").doesNotExist())
                .andExpect(jsonPath("$.remainingEvaluations").value(3))
                .andExpect(jsonPath("$.canGenerate").value(false));
        mockMvc.perform(post(URL).header("Authorization", bearer(user)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GROWTH_SUMMARY_NOT_READY"));
        verifyNoInteractions(llm);
    }

    @Test
    void 본인_평가_세_번_이후에만_최초_생성하고_같은_날은_거절한다() throws Exception {
        completed(3);
        mockMvc.perform(post(URL).param("userId", "99999").header("Authorization", bearer(user)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.evaluatedCount").value(3))
                .andExpect(jsonPath("$.summary").value("## 강점\n꾸준한 문제 풀이가 강점이에요."))
                .andExpect(jsonPath("$.unavailableReason").value("DAILY_LIMIT"));
        completed(5);
        mockMvc.perform(post(URL).header("Authorization", bearer(user)))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("GROWTH_SUMMARY_DAILY_LIMIT"));
        assertThat(jdbc.queryForObject("select count(*) from tbl_growth_summary where user_id=?", Integer.class, user.userId()))
                .isEqualTo(1);
        verify(llm, times(1)).complete(anyString(), anyString(), anyMap(), anyInt(), any(Duration.class));
    }

    @Test
    void 실패하면_기존_요약과_분석시각을_유지하고_즉시_재시도한다() {
        completed(8);
        LocalDateTime old = LocalDateTime.now(ZONE).minusDays(1).truncatedTo(ChronoUnit.MICROS);
        jdbc.update("insert into tbl_growth_summary(user_id,summary,evaluated_count,created_at) values (?,'기존 요약',3,?)",
                user.userId(), old);
        when(llm.complete(anyString(), anyString(), anyMap(), anyInt(), any(Duration.class))).thenThrow(new LlmException("검증 실패"));
        assertBusiness(() -> service.generate(user.memberId()), ErrorCode.GROWTH_SUMMARY_FAILED);
        var previous = service.get(user.memberId());
        assertThat(previous.summary()).isEqualTo("기존 요약");
        assertThat(previous.createdAt()).isEqualTo(old);
        assertThat(previous.evaluatedCount()).isEqualTo(3);
        assertThat(previous.canGenerate()).isTrue();
        when(llm.complete(anyString(), anyString(), anyMap(), anyInt(), any(Duration.class)))
                .thenReturn("{\"summary\":\"새 요약\"}");
        var saved = service.generate(user.memberId());
        assertThat(saved.summary()).isEqualTo("새 요약");
        assertThat(saved.evaluatedCount()).isEqualTo(8);
        assertThat(saved.createdAt().toLocalDate()).isEqualTo(LocalDateTime.now(ZONE).toLocalDate());
        assertThat(jdbc.queryForObject("select count(*) from tbl_growth_summary", Integer.class)).isEqualTo(1);
    }

    @Test
    void 잘못된_LLM_응답은_저장하지_않고_다시_요청할_수_있다() {
        completed(3);
        when(llm.complete(anyString(), anyString(), anyMap(), anyInt(), any(Duration.class))).thenReturn("not-json");
        assertBusiness(() -> service.generate(user.memberId()), ErrorCode.GROWTH_SUMMARY_FAILED);
        assertThat(jdbc.queryForObject("select count(*) from tbl_growth_summary", Integer.class)).isZero();
        when(llm.complete(anyString(), anyString(), anyMap(), anyInt(), any(Duration.class))).thenReturn("{\"summary\":\"   \"}");
        assertBusiness(() -> service.generate(user.memberId()), ErrorCode.GROWTH_SUMMARY_FAILED);
        assertThat(service.get(user.memberId()).canGenerate()).isTrue();
    }

    @Test
    void 동시_요청은_한_번만_호출하고_통계_갱신과_다른_사용자는_막지_않는다() throws Exception {
        completed(3);
        var other = fixtures.user();
        for (int i = 0; i < 3; i++) { fixtures.completedPractice(other); }
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        when(llm.complete(anyString(), anyString(), anyMap(), anyInt(), any(Duration.class))).thenAnswer(call -> {
            if (entered.getCount() > 0) {
                entered.countDown();
                if (!release.await(10, TimeUnit.SECONDS)) { throw new LlmException("검증 시간 초과"); }
            }
            return "{\"summary\":\"동시성 검증 요약\"}";
        });
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> service.generate(user.memberId()));
            try {
                assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
                assertBusiness(() -> service.generate(user.memberId()), ErrorCode.GROWTH_SUMMARY_IN_PROGRESS);
                var unrelated = workers.submit(() -> {
                    refreshService.refresh(user.userId());
                    return service.generate(other.memberId());
                });
                assertThat(unrelated.get(5, TimeUnit.SECONDS).evaluatedCount()).isEqualTo(3);
            } finally {
                release.countDown();
            }
            assertThat(first.get(5, TimeUnit.SECONDS).evaluatedCount()).isEqualTo(3);
        }
        verify(llm, times(2)).complete(anyString(), anyString(), anyMap(), anyInt(), any(Duration.class));
    }

    @Test
    void 최근_평가_열_개만_보내고_답안과_기업_비공개_총평은_제외한다() {
        completed(11);
        long evaluation = fixtures.companyEvaluation(user);
        jdbc.update("update tbl_evaluation set status='DONE',passed=true,summary='private-company',participant_feedback='public-company test@example.invalid 010-1234-5678',evaluated_at=? where evaluation_id=?",
                LocalDateTime.now(ZONE), evaluation);
        jdbc.update("update tbl_submission set status='PASSED',content='raw-answer' where submission_id=(select submission_id from tbl_evaluation where evaluation_id=?)", evaluation);
        var stranger = fixtures.user();
        fixtures.completedPractice(stranger);
        jdbc.update("update tbl_practice_submission set summary='stranger-feedback' where user_id=?", stranger.userId());
        service.generate(user.memberId());
        var input = ArgumentCaptor.forClass(String.class);
        verify(llm).complete(anyString(), input.capture(), anyMap(), anyInt(), any(Duration.class));
        var root = new JsonMapper().readTree(input.getValue());
        assertThat(root.get("recentEvaluations").size()).isEqualTo(10);
        assertThat(input.getValue()).contains("public-company").doesNotContain("private-company", "raw-answer", "stranger-feedback", "@statistics.invalid", "userId", "test@example.invalid", "010-1234-5678");
    }

    @Test
    void 입력을_읽는_중_평가가_늘어도_건수와_피드백은_같은_시점을_사용한다() throws Exception {
        completed(3);
        var counted = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        var paused = new AtomicBoolean();
        doAnswer(call -> {
            Object result = call.callRealMethod();
            if (paused.compareAndSet(false, true)) {
                counted.countDown();
                if (!resume.await(10, TimeUnit.SECONDS)) { throw new IllegalStateException("검증 시간 초과"); }
            }
            return result;
        }).when(statistics).getCurrent(user.memberId());
        try (var worker = Executors.newSingleThreadExecutor()) {
            var generation = worker.submit(() -> service.generate(user.memberId()));
            try {
                assertThat(counted.await(5, TimeUnit.SECONDS)).isTrue();
                fixtures.completedPractice(user);
            } finally {
                resume.countDown();
            }
            assertThat(generation.get(5, TimeUnit.SECONDS).evaluatedCount()).isEqualTo(3);
        }
        var prompt = ArgumentCaptor.forClass(String.class);
        verify(llm).complete(anyString(), prompt.capture(), anyMap(), anyInt(), any(Duration.class));
        var input = new JsonMapper().readTree(prompt.getValue());
        assertThat(input.get("evaluatedCount").asInt()).isEqualTo(3);
        assertThat(input.get("recentEvaluations").size()).isEqualTo(3);
        assertThat(service.get(user.memberId()).currentEvaluatedCount()).isEqualTo(4);
    }

    @Test
    void 예약_소유권을_잃으면_결과를_저장하거나_다른_예약을_해제하지_않는다() {
        completed(3);
        String key = "statistics:growth:member:" + user.memberId();
        when(llm.complete(anyString(), anyString(), anyMap(), anyInt(), any(Duration.class))).thenAnswer(call -> {
            redis.opsForValue().set(key, "replacement-test-owner", Duration.ofSeconds(10));
            return "{\"summary\":\"만료된 요청 결과\"}";
        });
        try {
            assertBusiness(() -> service.generate(user.memberId()), ErrorCode.GROWTH_SUMMARY_IN_PROGRESS);
            assertThat(jdbc.queryForObject("select count(*) from tbl_growth_summary", Integer.class)).isZero();
            assertThat(redis.opsForValue().get(key)).isEqualTo("replacement-test-owner");
        } finally {
            redis.delete(key);
        }
    }

    @Test
    void 로그인과_USER_권한이_필요하다() throws Exception {
        for (var request : List.of(get(URL), post(URL))) {
            mockMvc.perform(request).andExpect(status().isUnauthorized());
            mockMvc.perform(request.header("Authorization", "Bearer " + jwt.createAccessToken(user.memberId(), Role.COMPANY)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(llm);
    }

    private void completed(int count) {
        for (int i = 0; i < count; i++) { fixtures.completedPractice(user); }
    }

    private String bearer(UserFixture target) {
        return "Bearer " + jwt.createAccessToken(target.memberId(), Role.USER);
    }

    private void assertBusiness(ThrowingCallable action, ErrorCode expected) {
        assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(expected));
    }
}
