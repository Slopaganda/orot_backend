package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.practice.dto.PracticeGradingResult;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 제출된 연습 문제 풀이를 LLM으로 채점한다.
 * LLM은 평가 항목마다 판정만 하고, 점수 계산과 저장은 PracticeScoringService가 한다.
 * */
@Slf4j
@Service
public class PracticeGradingService {

    private static final int MAX_LOGGED_ANSWER_LENGTH = 2000;
    // 같은 답안은 같은 점수를 받도록 첫 시도는 무작위 없이 채점한다.
    // 다시 받을 때도 무작위가 없으면 똑같은 답이 또 오므로 조금 다르게 고르게 한다.
    private static final double FIRST_TEMPERATURE = 0.0;
    private static final double RETRY_TEMPERATURE = 0.2;

    private final PracticeSubmissionRepository practiceSubmissionRepository;
    private final PracticeCriteriaRepository practiceCriteriaRepository;
    private final PracticeGradingPromptBuilder practiceGradingPromptBuilder;
    private final PracticeGradingResponseFormat practiceGradingResponseFormat;
    private final PracticeScoringService practiceScoringService;
    private final PointRewardService pointRewardService;
    private final LlmClient llmClient;
    private final int maxAttempts;
    // 풀이 ID별 채점 요청 수. 1 이상이면 그 풀이를 채점하고 있다.
    // 채점 중에 같은 풀이의 요청이 또 오면 따로 채점하지 않고, 지금 채점이 끝난 뒤 한 번 더 돈다.
    // 서버 시작 복구와 새 제출이 겹쳐도 LLM을 동시에 부르지 않고, 실패 직후 들어온 다시 채점 요청도 놓치지 않는다.
    private final ConcurrentHashMap<Long, Integer> gradingRequests = new ConcurrentHashMap<>();

    public PracticeGradingService(
            PracticeSubmissionRepository practiceSubmissionRepository,
            PracticeCriteriaRepository practiceCriteriaRepository,
            PracticeGradingPromptBuilder practiceGradingPromptBuilder,
            PracticeGradingResponseFormat practiceGradingResponseFormat,
            PracticeScoringService practiceScoringService,
            PointRewardService pointRewardService,
            LlmClient llmClient,
            @Value("${practice.grading.max-attempts}") int maxAttempts
            ) {
        this.practiceSubmissionRepository = practiceSubmissionRepository;
        this.practiceCriteriaRepository = practiceCriteriaRepository;
        this.practiceGradingPromptBuilder = practiceGradingPromptBuilder;
        this.practiceGradingResponseFormat = practiceGradingResponseFormat;
        this.practiceScoringService = practiceScoringService;
        this.pointRewardService = pointRewardService;
        this.llmClient = llmClient;
        this.maxAttempts = maxAttempts;
    }

    /**
     * 풀이 하나를 채점한다.
     * 평가 중(EVALUATING)인 풀이만 채점한다. 채점이 끝났거나 실패로 기록된 풀이는 건너뛴다.
     * LLM 답변을 기다리는 동안 DB 연결을 잡고 있지 않도록 이 메서드에는 트랜잭션을 걸지 않는다.
     * 저장은 PracticeScoringService에 풀이 ID만 넘겨서 맡기므로, 저장하는 쪽이 그때의 최신 상태를 읽는다.
     * LLM 호출이 실패하거나 답변이 평가 항목과 맞지 않으면 정해진 횟수까지 다시 받는다.
     * LLM이 시간 안에 답하지 않은 경우는 다시 받지 않고 바로 실패로 기록한다.
     * 끝내 실패하면 풀이를 FAILED로 기록하고 예외를 밖으로 던지지 않는다.
     * 같은 풀이를 이미 채점하고 있으면 LLM을 부르지 않고 넘어간다(서버 한 대 기준).
     *
     * @param practiceSubmissionId 채점할 풀이 ID
     * */
    public void grade(Long practiceSubmissionId) {
        if (gradingRequests.merge(practiceSubmissionId, 1, Integer::sum) > 1) {
            log.info("이미 채점하고 있는 연습 풀이라 지금 채점이 끝난 뒤 다시 확인합니다. practiceSubmissionId={}",
                    practiceSubmissionId);
            return;
        }

        // 채점하는 동안 들어온 요청이 있으면 한 번 더 돈다. 이미 끝난 풀이면 gradeOnce가 LLM을 부르지 않고 넘어간다.
        boolean finished = false;
        try {
            do {
                gradeOnce(practiceSubmissionId);
            } while (gradingRequests.compute(practiceSubmissionId, (id, count) -> count == 1 ? null : 1) != null);
            finished = true;
        } finally {
            // gradeOnce가 잡지 못한 오류(Error)로 끝나도 "채점 중" 표시를 지운다. 남아 있으면 이 풀이는 복구도 다시 채점도 되지 않는다.
            if (!finished) {
                gradingRequests.remove(practiceSubmissionId);
            }
        }
    }

    private void gradeOnce(Long practiceSubmissionId) {
        try {
            // 1. 채점할 풀이와 평가 항목 읽기
            PracticeSubmission practiceSubmission = practiceSubmissionRepository.findWithProblemById(practiceSubmissionId)
                    .orElseThrow(() -> new IllegalArgumentException("채점할 풀이를 찾을 수 없습니다."));

            if (practiceSubmission.getStatus() != PracticeSubmissionStatus.EVALUATING) {
                return;
            }

            List<PracticeCriteria> practiceCriteriaList = practiceCriteriaRepository
                    .findByPracticeProblemOrderByPracticeCriteriaIdAsc(practiceSubmission.getPracticeProblem());

            // 2. LLM에 판정을 받아 점수 계산과 결과 저장
            String userPrompt = practiceGradingPromptBuilder.userPrompt(practiceSubmission, practiceCriteriaList);
            judgeAndScore(practiceSubmissionId,
                    practiceGradingPromptBuilder.systemPrompt(),
                    userPrompt,
                    practiceGradingResponseFormat.schema(practiceCriteriaList, practiceSubmission.getContent(), userPrompt));

            // 3. 통과했으면 마을 포인트 지급
            rewardPoint(practiceSubmissionId);
        } catch (RuntimeException e) {
            log.warn("연습 풀이 채점에 실패했습니다. practiceSubmissionId={}", practiceSubmissionId, e);
            recordFailure(practiceSubmissionId);
        }
    }

    /**
     * 평가 중(EVALUATING)에 멈춰 있는 풀이를 제출 순서대로 모두 채점한다.
     * 채점을 기다리는 줄은 서버 메모리에만 있어서, 서버가 꺼지면 기다리던 풀이가 평가 중인 채로 남는다.
     * 서버가 켜질 때 이 메서드를 불러 그 풀이들을 다시 채점한다.
     * 서버가 한 대일 때만 맞다. 여러 대면 다른 서버가 채점하고 있는 풀이도 함께 집는다.
     * */
    public void resumeUnfinished() {
        List<Long> practiceSubmissionIds =
                practiceSubmissionRepository.findIdsByStatus(PracticeSubmissionStatus.EVALUATING);

        if (practiceSubmissionIds.isEmpty()) {
            return;
        }

        log.info("평가 중에 멈춰 있던 연습 풀이 {}건을 다시 채점합니다.", practiceSubmissionIds.size());
        practiceSubmissionIds.forEach(this::grade);
    }

    /**
     * 제출한 지 오래됐는데 아직 평가 중(EVALUATING)인 풀이를 제출 순서대로 다시 채점한다.
     * 지금 채점하고 있는 풀이는 멈춘 것이 아니므로 건너뛴다.
     * 채점 줄에서 기다리던 풀이가 섞여도 괜찮다. 여기서 먼저 채점하면, 줄에서 차례가 왔을 때 이미 끝난 풀이라 넘어간다.
     *
     * @param submittedBefore 이 시각보다 먼저 제출된 풀이만 찾는다
     * */
    public void recoverStuck(LocalDateTime submittedBefore) {
        List<Long> practiceSubmissionIds = practiceSubmissionRepository
                .findIdsByStatusAndCreatedAtBefore(PracticeSubmissionStatus.EVALUATING, submittedBefore);

        for (Long practiceSubmissionId : practiceSubmissionIds) {
            if (gradingRequests.containsKey(practiceSubmissionId)) {
                continue;
            }

            log.info("평가 중에 멈춘 연습 풀이를 다시 채점합니다. practiceSubmissionId={}", practiceSubmissionId);
            grade(practiceSubmissionId);
        }
    }

    // LLM 호출은 가끔 실패하고, 같은 입력에도 평가 항목과 맞지 않는 답이 올 수 있어 그런 실패는 다시 받아 본다.
    private void judgeAndScore(Long practiceSubmissionId, String systemPrompt, String userPrompt,
                               Map<String, Object> responseSchema) {
        RuntimeException lastFailure = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            String content = null;
            try {
                content = llmClient.complete(systemPrompt, userPrompt, responseSchema,
                        attempt == 1 ? FIRST_TEMPERATURE : RETRY_TEMPERATURE);
                PracticeGradingResult practiceGradingResult = practiceGradingResponseFormat.parse(content);

                practiceScoringService.score(practiceSubmissionId,
                        practiceGradingResult.practiceJudgments(), practiceGradingResult.summary());

                return;
            } catch (LlmTimeoutException e) {
                // 시간 안에 답하지 못한 LLM은 바로 다시 불러도 같을 가능성이 높아, 채점 줄을 오래 막지 않도록 그만둔다.
                throw e;
            } catch (LlmException | IllegalArgumentException e) {
                lastFailure = e;
                // 답변을 받고도 실패했으면 왜 맞지 않았는지 볼 수 있게 답변 원문을 남긴다.
                log.warn("연습 풀이 채점 시도가 실패했습니다. practiceSubmissionId={}, 시도={}/{}, 이유={}, 답변={}",
                        practiceSubmissionId, attempt, maxAttempts, e.getMessage(), abbreviate(content));
            }
        }

        throw lastFailure;
    }

    private static String abbreviate(String text) {
        if (text == null || text.length() <= MAX_LOGGED_ANSWER_LENGTH) {
            return text;
        }

        return text.substring(0, MAX_LOGGED_ANSWER_LENGTH) + "...(" + text.length() + "자)";
    }

    // 채점 결과는 이미 저장됐으므로 지급에 실패해도 채점 실패로 기록하지 않는다. 못 준 포인트는 PointRewardRecoveryScheduler가 다시 준다.
    private void rewardPoint(Long practiceSubmissionId) {
        try {
            pointRewardService.reward(practiceSubmissionId);
        } catch (RuntimeException e) {
            log.warn("마을 포인트를 주지 못했습니다. practiceSubmissionId={}", practiceSubmissionId, e);
        }
    }

    // 실패 기록까지 실패해도(풀이가 없거나 그사이 채점이 끝난 경우) 채점 스레드가 죽지 않게 한다.
    private void recordFailure(Long practiceSubmissionId) {
        try {
            practiceScoringService.fail(practiceSubmissionId);
        } catch (RuntimeException e) {
            log.warn("연습 풀이의 채점 실패를 기록하지 못했습니다. practiceSubmissionId={}", practiceSubmissionId, e);
        }
    }
}
