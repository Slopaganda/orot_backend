package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.ConditionCheck;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.practice.support.PracticeGradingPromptBuilder;
import com.slop.orot.domain.practice.support.PracticeGradingResponseFormat;
import com.slop.orot.domain.village.service.PointRewardService;
import com.slop.orot.infra.ai.LlmClient;
import com.slop.orot.infra.ai.LlmException;
import com.slop.orot.infra.ai.LlmTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PracticeGradingServiceTest {

    private static final Long SUBMISSION_ID = 31L;
    private static final Long FIND_ID = 1L;
    private static final Long JUDGE_ID = 2L;
    private static final int MAX_ATTEMPTS = 3;
    private static final String CONTENT = "가장 느린 구간은 3020ms다.\n원인은 인덱스가 없어서다.";
    private static final String LLM_ANSWER = """
            {"analysis":"조건 1은 충족, 조건 2는 언급 없음.",
             "item_1":{"met":true,"reason":"지연 구간을 찾았어요."},
             "item_2":{"check_1":{"met":true,"evidence":["원인은 인덱스가 없어서다."]},
                       "check_2":{"met":false,"evidence":[]},
                       "reason":"원인만 적었어요."},
             "summary":"원인은 잘 찾았어요."}
            """;

    @Mock
    private PracticeSubmissionRepository practiceSubmissionRepository;

    @Mock
    private PracticeCriteriaRepository practiceCriteriaRepository;

    @Mock
    private PracticeScoringService practiceScoringService;

    @Mock
    private PointRewardService pointRewardService;

    @Mock
    private LlmClient llmClient;

    private PracticeGradingService practiceGradingService;

    private PracticeProblem problem;
    private PracticeSubmission submission;

    @BeforeEach
    void setUp() {
        practiceGradingService = new PracticeGradingService(practiceSubmissionRepository, practiceCriteriaRepository,
                new PracticeGradingPromptBuilder(), new PracticeGradingResponseFormat(JsonMapper.builder().build()),
                practiceScoringService, pointRewardService, llmClient, MAX_ATTEMPTS);

        problem = PracticeProblem.builder()
                .title("느린 주문 조회 API")
                .situation("주문 조회 API의 평균 응답이 3200ms다.")
                .requirement("원인을 찾고 해결 방법을 정하세요.")
                .passScore(60)
                .build();
        submission = PracticeSubmission.builder().practiceProblem(problem).content(CONTENT).build();
    }

    @Test
    @DisplayName("LLM 판정을 받아 풀이 ID, 항목별 판정, 총평을 점수 계산에 넘긴다")
    void grade_passesJudgmentsToScoring() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn(LLM_ANSWER);

        practiceGradingService.grade(SUBMISSION_ID);

        verify(practiceScoringService).score(SUBMISSION_ID, List.of(
                new PracticeJudgment(FIND_ID, true, null, "지연 구간을 찾았어요."),
                new PracticeJudgment(JUDGE_ID, false, List.of(
                        new ConditionCheck(1, true, List.of("원인은 인덱스가 없어서다.")),
                        new ConditionCheck(2, false, List.of())), "원인만 적었어요.")),
                "원인은 잘 찾았어요.");
        verify(practiceScoringService, never()).fail(any());
    }

    @Test
    @DisplayName("채점 결과를 저장한 뒤 포인트 지급을 맡기고, 지급에 실패해도 채점 실패로 기록하지 않는다")
    void grade_rewardFails_keepsGrading() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn(LLM_ANSWER);
        willThrow(new IllegalStateException("DB 오류")).given(pointRewardService).reward(SUBMISSION_ID);

        practiceGradingService.grade(SUBMISSION_ID);

        InOrder inOrder = inOrder(practiceScoringService, pointRewardService);
        inOrder.verify(practiceScoringService).score(eq(SUBMISSION_ID), anyList(), anyString());
        inOrder.verify(pointRewardService).reward(SUBMISSION_ID);
        verify(practiceScoringService, never()).fail(any());
    }

    @Test
    @DisplayName("LLM에는 지시문, 문제·평가 항목·답안이 담긴 입력, 이 문제의 평가 항목에 맞춘 답변 모양을 보낸다")
    @SuppressWarnings("unchecked")
    void grade_sendsPromptWithAnswer() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn(LLM_ANSWER);

        practiceGradingService.grade(SUBMISSION_ID);

        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> responseSchema = ArgumentCaptor.forClass(Map.class);
        verify(llmClient).complete(systemPrompt.capture(), userPrompt.capture(), responseSchema.capture(), eq(0.0));
        assertThat(systemPrompt.getValue()).contains("채점자");
        assertThat(userPrompt.getValue()).contains("느린 주문 조회 API", "정답 값: 3020", "조건 2. 해결 방법을 제안한다", CONTENT);
        assertThat((List<String>) responseSchema.getValue().get("required"))
                .containsExactly("analysis", "item_1", "item_2", "summary");
    }

    @Test
    @DisplayName("채점이 끝났거나 실패로 기록된 풀이는 LLM을 부르지 않고 넘어간다")
    void grade_notEvaluating_skips() {
        given(practiceSubmissionRepository.findWithProblemById(SUBMISSION_ID)).willReturn(Optional.of(submission));

        for (PracticeSubmissionStatus status : List.of(PracticeSubmissionStatus.DONE, PracticeSubmissionStatus.FAILED)) {
            ReflectionTestUtils.setField(submission, "status", status);

            practiceGradingService.grade(SUBMISSION_ID);
        }

        verify(llmClient, never()).complete(any(), any(), any(), anyDouble());
        verify(practiceScoringService, never()).score(any(), any(), any());
        verify(practiceScoringService, never()).fail(any());
    }

    @Test
    @DisplayName("LLM 답변을 읽을 수 없으면 다시 받아서 채점한다")
    void grade_unreadableThenValid_scoresOnRetry() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn("이 답안은 채점할 수 없습니다.", LLM_ANSWER);

        practiceGradingService.grade(SUBMISSION_ID);

        // 첫 시도는 무작위 없이, 다시 받을 때는 다른 답이 오도록 부른다
        InOrder order = inOrder(llmClient);
        order.verify(llmClient).complete(anyString(), anyString(), anyMap(), eq(0.0));
        order.verify(llmClient).complete(anyString(), anyString(), anyMap(), eq(0.2));
        verify(practiceScoringService).score(any(), any(), any());
        verify(practiceScoringService, never()).fail(any());
    }

    @Test
    @DisplayName("판정이 평가 항목과 맞지 않아 점수 계산이 거절되면 다시 받아서 채점한다")
    void grade_scoringRejectsThenAccepts_scoresOnRetry() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn(LLM_ANSWER);
        willThrow(new IllegalArgumentException("조건별 결과의 개수가 채점 조건과 다릅니다."))
                .willDoNothing()
                .given(practiceScoringService).score(any(), any(), any());

        practiceGradingService.grade(SUBMISSION_ID);

        verify(llmClient, times(2)).complete(anyString(), anyString(), anyMap(), anyDouble());
        verify(practiceScoringService, times(2)).score(any(), any(), any());
        verify(practiceScoringService, never()).fail(any());
    }

    @Test
    @DisplayName("그사이 채점이 끝난 풀이라서 저장이 거절되면 다시 받지 않는다")
    void grade_alreadyDoneWhileGrading_doesNotRetry() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn(LLM_ANSWER);
        willThrow(new IllegalStateException("이미 채점이 끝난 풀이입니다."))
                .given(practiceScoringService).score(any(), any(), any());

        practiceGradingService.grade(SUBMISSION_ID);

        verify(llmClient, times(1)).complete(anyString(), anyString(), anyMap(), anyDouble());
    }

    @Test
    @DisplayName("LLM이 시간 안에 답하지 않으면 다시 받지 않고 바로 실패로 기록한다")
    void grade_llmTimeout_failsWithoutRetry() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble()))
                .willThrow(new LlmTimeoutException("LLM이 정해진 시간 안에 답하지 않았습니다.", null));

        practiceGradingService.grade(SUBMISSION_ID);

        verify(llmClient, times(1)).complete(anyString(), anyString(), anyMap(), anyDouble());
        verify(practiceScoringService).fail(SUBMISSION_ID);
    }

    @Test
    @DisplayName("LLM 호출이 정해진 횟수만큼 실패하면 풀이를 실패로 기록한다")
    void grade_llmFails_recordsFailure() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willThrow(new LlmException("LLM 호출에 실패했습니다."));

        practiceGradingService.grade(SUBMISSION_ID);

        verify(llmClient, times(MAX_ATTEMPTS)).complete(anyString(), anyString(), anyMap(), anyDouble());
        verify(practiceScoringService).fail(SUBMISSION_ID);
        verify(practiceScoringService, never()).score(any(), any(), any());
    }

    @Test
    @DisplayName("LLM 답변을 끝까지 읽을 수 없으면 풀이를 실패로 기록한다")
    void grade_unreadableAnswer_recordsFailure() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn("이 답안은 채점할 수 없습니다.");

        practiceGradingService.grade(SUBMISSION_ID);

        verify(practiceScoringService).fail(SUBMISSION_ID);
        verify(practiceScoringService, never()).score(any(), any(), any());
    }

    @Test
    @DisplayName("점수 계산이 끝까지 거절되면 풀이를 실패로 기록한다")
    void grade_scoringRejects_recordsFailure() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn(LLM_ANSWER);
        willThrow(new IllegalArgumentException("판정이 평가 항목과 맞지 않습니다."))
                .given(practiceScoringService).score(any(), any(), any());

        practiceGradingService.grade(SUBMISSION_ID);

        verify(practiceScoringService, times(MAX_ATTEMPTS)).score(any(), any(), any());
        verify(practiceScoringService).fail(SUBMISSION_ID);
    }

    @Test
    @DisplayName("풀이가 없어 실패 기록까지 실패해도 예외를 밖으로 던지지 않는다")
    void grade_missingSubmission_doesNotThrow() {
        given(practiceSubmissionRepository.findWithProblemById(SUBMISSION_ID)).willReturn(Optional.empty());
        willThrow(new IllegalArgumentException("채점할 풀이를 찾을 수 없습니다."))
                .given(practiceScoringService).fail(SUBMISSION_ID);

        assertThatCode(() -> practiceGradingService.grade(SUBMISSION_ID)).doesNotThrowAnyException();

        verify(llmClient, never()).complete(any(), any(), any(), anyDouble());
    }

    @Test
    @DisplayName("평가 중에 멈춰 있는 풀이를 제출 순서대로 모두 채점한다")
    void resumeUnfinished_gradesAllEvaluating() {
        given(practiceSubmissionRepository.findIdsByStatus(PracticeSubmissionStatus.EVALUATING))
                .willReturn(List.of(SUBMISSION_ID, 32L));
        givenSubmissionAndCriteria();
        given(practiceSubmissionRepository.findWithProblemById(32L)).willReturn(Optional.of(submission));
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn(LLM_ANSWER);

        practiceGradingService.resumeUnfinished();

        InOrder inOrder = inOrder(practiceScoringService);
        inOrder.verify(practiceScoringService).score(eq(SUBMISSION_ID), any(), any());
        inOrder.verify(practiceScoringService).score(eq(32L), any(), any());
    }

    @Test
    @DisplayName("멈춰 있는 풀이 하나가 실패해도 나머지는 계속 채점한다")
    void resumeUnfinished_oneFails_continues() {
        given(practiceSubmissionRepository.findIdsByStatus(PracticeSubmissionStatus.EVALUATING))
                .willReturn(List.of(30L, SUBMISSION_ID));
        given(practiceSubmissionRepository.findWithProblemById(30L)).willReturn(Optional.empty());
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn(LLM_ANSWER);

        practiceGradingService.resumeUnfinished();

        verify(practiceScoringService).fail(30L);
        verify(practiceScoringService).score(eq(SUBMISSION_ID), any(), any());
    }

    @Test
    @DisplayName("평가 중에 멈춰 있는 풀이가 없으면 아무것도 하지 않는다")
    void resumeUnfinished_none_doesNothing() {
        given(practiceSubmissionRepository.findIdsByStatus(PracticeSubmissionStatus.EVALUATING)).willReturn(List.of());

        practiceGradingService.resumeUnfinished();

        verify(practiceSubmissionRepository, never()).findWithProblemById(any());
        verify(llmClient, never()).complete(any(), any(), any(), anyDouble());
    }

    @Test
    @DisplayName("오래 멈춘 풀이를 제출 순서대로 채점하고, 하나가 실패해도 나머지는 계속 채점한다")
    void recoverStuck_gradesOldEvaluating() {
        LocalDateTime submittedBefore = LocalDateTime.of(2026, 12, 18, 12, 0);
        given(practiceSubmissionRepository.findIdsByStatusAndCreatedAtBefore(
                PracticeSubmissionStatus.EVALUATING, submittedBefore)).willReturn(List.of(30L, SUBMISSION_ID));
        given(practiceSubmissionRepository.findWithProblemById(30L)).willReturn(Optional.empty());
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willReturn(LLM_ANSWER);

        practiceGradingService.recoverStuck(submittedBefore);

        InOrder inOrder = inOrder(practiceScoringService);
        inOrder.verify(practiceScoringService).fail(30L);
        inOrder.verify(practiceScoringService).score(eq(SUBMISSION_ID), any(), any());
    }

    @Test
    @DisplayName("지금 채점하고 있는 풀이는 멈춘 것으로 보지 않는다")
    void recoverStuck_alreadyGrading_skips() throws Exception {
        given(practiceSubmissionRepository.findIdsByStatusAndCreatedAtBefore(any(), any()))
                .willReturn(List.of(SUBMISSION_ID));
        givenSubmissionAndCriteria();
        CountDownLatch llmCalled = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willAnswer(invocation -> {
            llmCalled.countDown();
            release.await(5, TimeUnit.SECONDS);
            return LLM_ANSWER;
        });

        Thread first = new Thread(() -> practiceGradingService.grade(SUBMISSION_ID));
        first.start();
        assertThat(llmCalled.await(5, TimeUnit.SECONDS)).isTrue();

        practiceGradingService.recoverStuck(LocalDateTime.now());
        release.countDown();
        first.join(5000);

        // 건너뛰었으므로 채점이 끝난 뒤 다시 확인하는 일도 없다.
        verify(practiceSubmissionRepository, times(1)).findWithProblemById(SUBMISSION_ID);
    }

    @Test
    @DisplayName("채점이 예상 못 한 오류(Error)로 끝나도 그 풀이를 다시 채점할 수 있다")
    void grade_error_canGradeAgain() {
        givenSubmissionAndCriteria();
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble()))
                .willThrow(new StackOverflowError()).willReturn(LLM_ANSWER);

        assertThatThrownBy(() -> practiceGradingService.grade(SUBMISSION_ID)).isInstanceOf(StackOverflowError.class);
        practiceGradingService.grade(SUBMISSION_ID);

        verify(practiceScoringService).score(eq(SUBMISSION_ID), any(), any());
    }

    private void givenSubmissionAndCriteria() {
        PracticeCriteria find = PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.FIND)
                .item("가장 큰 지연 구간의 시간을 찾았는가")
                .expectedValue("3020")
                .maxScore(40)
                .build();
        PracticeCriteria judge = PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.JUDGE)
                .item("원인과 해결 방법을 설명했는가")
                .conditions(List.of("원인을 말한다", "해결 방법을 제안한다"))
                .maxScore(60)
                .build();
        ReflectionTestUtils.setField(find, "practiceCriteriaId", FIND_ID);
        ReflectionTestUtils.setField(judge, "practiceCriteriaId", JUDGE_ID);

        given(practiceSubmissionRepository.findWithProblemById(SUBMISSION_ID)).willReturn(Optional.of(submission));
        given(practiceCriteriaRepository.findByPracticeProblemOrderByPracticeCriteriaIdAsc(problem))
                .willReturn(List.of(find, judge));
    }

    @Test
    @DisplayName("같은 풀이를 이미 채점하고 있으면 LLM을 동시에 부르지 않고, 채점이 끝난 풀이는 다시 채점하지 않는다")
    void grade_alreadyGrading_skips() throws Exception {
        givenSubmissionAndCriteria();
        willAnswer(invocation -> {
            submission.completeEvaluation(70, "총평", LocalDateTime.now());
            return null;
        }).given(practiceScoringService).score(eq(SUBMISSION_ID), anyList(), anyString());
        CountDownLatch llmCalled = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willAnswer(invocation -> {
            llmCalled.countDown();
            release.await(5, TimeUnit.SECONDS);
            return LLM_ANSWER;
        });

        Thread first = new Thread(() -> practiceGradingService.grade(SUBMISSION_ID));
        first.start();
        assertThat(llmCalled.await(5, TimeUnit.SECONDS)).isTrue();

        practiceGradingService.grade(SUBMISSION_ID);
        release.countDown();
        first.join(5000);

        verify(llmClient, times(1)).complete(anyString(), anyString(), anyMap(), anyDouble());
        verify(practiceScoringService, times(1)).score(eq(SUBMISSION_ID), anyList(), anyString());
    }


    @Test
    @DisplayName("채점 중에 같은 풀이의 요청이 또 오면 지금 채점이 끝난 뒤 한 번 더 확인한다")
    void grade_requestedWhileGrading_runsAgainAfter() throws Exception {
        givenSubmissionAndCriteria();
        CountDownLatch llmCalled = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        given(llmClient.complete(anyString(), anyString(), anyMap(), anyDouble())).willAnswer(invocation -> {
            llmCalled.countDown();
            release.await(5, TimeUnit.SECONDS);
            throw new LlmException("LLM 서버 오류");
        }).willReturn(LLM_ANSWER);

        Thread first = new Thread(() -> practiceGradingService.grade(SUBMISSION_ID));
        first.start();
        assertThat(llmCalled.await(5, TimeUnit.SECONDS)).isTrue();

        // 첫 채점이 아직 돌고 있을 때 다시 채점 요청이 들어온다. 이 호출은 바로 돌아오고 앞선 채점이 한 번 더 돈다.
        practiceGradingService.grade(SUBMISSION_ID);
        release.countDown();
        first.join(5000);

        verify(practiceSubmissionRepository, times(2)).findWithProblemById(SUBMISSION_ID);
    }

}
