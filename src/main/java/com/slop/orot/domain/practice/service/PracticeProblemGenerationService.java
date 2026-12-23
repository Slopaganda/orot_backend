package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateResponse;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.practice.support.PracticeGenerationPromptBuilder;
import com.slop.orot.domain.practice.support.PracticeGenerationResponseFormat;
import com.slop.orot.domain.practice.support.PracticeProblemDraftValidator;
import com.slop.orot.domain.practice.support.PracticeProblemReviewer;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.ai.LlmClient;
import com.slop.orot.infra.ai.LlmException;
import com.slop.orot.infra.ai.LlmTimeoutException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * LLM으로 연습 문제와 평가 기준표를 만들어 저장한다.
 * - PRAC-001: 답변이 정해진 형식인지, 배점 합계가 100점인지, 핵심 값이 자료에 있는지 코드로 확인하고, 걸리면 다시 만든다.
 * - PRAC-002: 형식을 통과한 문제의 계산식과 출제 의도를 코드로 검수하고, 걸리면 다시 만든다.
 *   검수를 통과해도 확인 필요(NEEDS_CHECK)로 저장하고, 관리자가 확인한 뒤 공개한다.
 * */
@Slf4j
@Service
public class PracticeProblemGenerationService {

    private static final int EXISTING_TITLE_LIMIT = 20;
    private static final int MAX_LOGGED_ANSWER_LENGTH = 2000;

    private final FieldRepository fieldRepository;
    private final PracticeProblemRepository practiceProblemRepository;
    private final PracticeProblemWriter practiceProblemWriter;
    private final PracticeGenerationPromptBuilder practiceGenerationPromptBuilder;
    private final PracticeGenerationResponseFormat practiceGenerationResponseFormat;
    private final PracticeProblemDraftValidator practiceProblemDraftValidator;
    private final PracticeProblemReviewer practiceProblemReviewer;
    private final LlmClient llmClient;
    private final int maxAttempts;
    private final int maxTokens;
    private final Duration timeout;
    private final Duration totalTimeout;

    public PracticeProblemGenerationService(
            FieldRepository fieldRepository,
            PracticeProblemRepository practiceProblemRepository,
            PracticeProblemWriter practiceProblemWriter,
            PracticeGenerationPromptBuilder practiceGenerationPromptBuilder,
            PracticeGenerationResponseFormat practiceGenerationResponseFormat,
            PracticeProblemDraftValidator practiceProblemDraftValidator,
            PracticeProblemReviewer practiceProblemReviewer,
            LlmClient llmClient,
            @Value("${practice.generation.max-attempts}") int maxAttempts,
            @Value("${practice.generation.max-tokens}") int maxTokens,
            @Value("${practice.generation.timeout-seconds}") long timeoutSeconds,
            @Value("${practice.generation.total-timeout-seconds}") long totalTimeoutSeconds) {
        this.fieldRepository = fieldRepository;
        this.practiceProblemRepository = practiceProblemRepository;
        this.practiceProblemWriter = practiceProblemWriter;
        this.practiceGenerationPromptBuilder = practiceGenerationPromptBuilder;
        this.practiceGenerationResponseFormat = practiceGenerationResponseFormat;
        this.practiceProblemDraftValidator = practiceProblemDraftValidator;
        this.practiceProblemReviewer = practiceProblemReviewer;
        this.llmClient = llmClient;
        this.maxAttempts = maxAttempts;
        this.maxTokens = maxTokens;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.totalTimeout = Duration.ofSeconds(totalTimeoutSeconds);
    }

    /**
     * 연습 문제 하나를 만들어 저장한다.
     * LLM 호출이 오래 걸리므로(한 번에 몇 분) 트랜잭션 없이 부르고, 저장만 PracticeProblemWriter가 트랜잭션으로 한다.
     *
     * @param request 분야, 난이도, 주제(선택)
     * @return 저장된 문제 ID와 상태, 검수 사유
     * @throws BusinessException FIELD_NOT_FOUND: 분야가 없을 때,
     *                           PRACTICE_GENERATION_FAILED: 정해진 횟수 안에 형식에 맞는 문제를 받지 못했거나,
     *                           LLM이 시간 안에 답하지 않았거나, 생성 전체에 쓸 수 있는 시간을 다 썼을 때
     * */
    public PracticeProblemGenerateResponse generate(PracticeProblemGenerateRequest request) {
        Field field = fieldRepository.findById(request.fieldId())
                .orElseThrow(() -> new BusinessException(ErrorCode.FIELD_NOT_FOUND));

        List<String> existingTitles = practiceProblemRepository.findRecentTitles(
                field.getFieldId(), request.difficulty(), PageRequest.of(0, EXISTING_TITLE_LIMIT));

        List<String> previousProblems = List.of();
        // 검수에 걸린 초안. 남은 시도에서 검수까지 통과하는 초안을 못 만들면 이 초안을 확인 필요로 저장한다.
        PracticeProblemDraft checkDraft = null;
        List<String> checkDraftReasons = List.of();
        // 답이 느리게 오다 끊기면 시간 초과가 아니라 일반 실패로 잡혀 다시 시도한다.
        // 시도마다 시간을 다 쓰면 한 요청이 (시도 횟수 × 대기 시간)만큼 걸리므로, 생성 전체에 쓸 시간을 따로 정한다.
        long deadline = System.nanoTime() + totalTimeout.toNanos();
        int attempts = 0;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            Duration remaining = Duration.ofNanos(deadline - System.nanoTime());
            if (remaining.isNegative() || remaining.isZero()) {
                log.warn("연습 문제 생성에 쓸 시간을 다 썼습니다. fieldId={}, difficulty={}, attempts={}",
                        field.getFieldId(), request.difficulty(), attempts);
                break;
            }
            attempts = attempt;
            // 남은 시간이 한 번 기다릴 시간보다 짧으면 남은 시간만큼만 기다린다.
            Duration attemptTimeout = remaining.compareTo(timeout) < 0 ? remaining : timeout;

            String userPrompt = practiceGenerationPromptBuilder.userPrompt(
                    field.getFieldName(), request.difficulty(), request.topic(), existingTitles, previousProblems,
                    attempt, maxAttempts);

            String answer = null;
            PracticeProblemDraft draft;
            try {
                answer = llmClient.complete(practiceGenerationPromptBuilder.systemPrompt(), userPrompt,
                        practiceGenerationResponseFormat.schema(), maxTokens, attemptTimeout);
                draft = practiceGenerationResponseFormat.parse(answer);
            } catch (LlmTimeoutException e) {
                // 시간 초과는 다시 불러도 같은 결과일 가능성이 높아 더 시도하지 않는다.
                // 앞서 검수에 걸려 보관해 둔 초안이 있으면 아래에서 확인 필요로 저장한다.
                log.warn("연습 문제 생성이 시간 안에 끝나지 않았습니다. fieldId={}, difficulty={}, attempt={}",
                        field.getFieldId(), request.difficulty(), attempt, e);
                break;
            } catch (LlmException | IllegalArgumentException e) {
                log.warn("연습 문제 생성 답변을 받지 못했습니다. attempt={}/{}, reason={}, answer={}",
                        attempt, maxAttempts, e.getMessage(), abbreviate(answer));
                previousProblems = e instanceof IllegalArgumentException ? List.of(e.getMessage()) : List.of();
                continue;
            }

            List<String> problems = practiceProblemDraftValidator.validate(draft);
            if (!problems.isEmpty()) {
                log.warn("연습 문제 초안이 형식 검증에 걸렸습니다. attempt={}/{}, problems={}, answer={}",
                        attempt, maxAttempts, problems, abbreviate(answer));
                previousProblems = problems;
                continue;
            }

            List<String> checkReasons = practiceProblemReviewer.review(draft);
            if (!checkReasons.isEmpty() && attempt < maxAttempts) {
                // 계산식이나 단서가 자료와 안 맞으면 남은 시도로 고쳐 보게 한다. 그래도 안 되면 이 초안을 확인 필요로 저장한다.
                log.warn("연습 문제 초안이 검수에 걸렸습니다. attempt={}/{}, reasons={}", attempt, maxAttempts, checkReasons);
                checkDraft = draft;
                checkDraftReasons = checkReasons;
                previousProblems = checkReasons;
                continue;
            }

            return save(field, request, draft, checkReasons, attempt);
        }

        // 시도를 다 썼거나, 시간 초과로 멈췄을 때 검수에 걸린 초안이 있으면 버리지 않고 확인 필요로 저장한다.
        if (checkDraft != null) {
            return save(field, request, checkDraft, checkDraftReasons, attempts);
        }

        throw new BusinessException(ErrorCode.PRACTICE_GENERATION_FAILED);
    }

    private PracticeProblemGenerateResponse save(Field field, PracticeProblemGenerateRequest request,
                                                 PracticeProblemDraft draft, List<String> checkReasons, int attempts) {
        PracticeProblem practiceProblem = practiceProblemWriter.save(field, request.difficulty(), draft, checkReasons);

        log.info("연습 문제를 만들었습니다. practiceProblemId={}, status={}, attempts={}",
                practiceProblem.getPracticeProblemId(), practiceProblem.getStatus(), attempts);

        return new PracticeProblemGenerateResponse(practiceProblem.getPracticeProblemId(),
                practiceProblem.getStatus(), practiceProblem.getCheckReason(), attempts);
    }

    // 형식 검증에 걸린 원인을 운영 중에 볼 수 있도록 답변 앞부분을 남긴다.
    private static String abbreviate(String answer) {
        if (answer == null || answer.length() <= MAX_LOGGED_ANSWER_LENGTH) {
            return answer;
        }

        return answer.substring(0, MAX_LOGGED_ANSWER_LENGTH) + "...(" + answer.length() + "자)";
    }
}
