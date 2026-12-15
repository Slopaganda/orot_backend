package com.slop.orot.domain.evaluation.service;

import com.slop.orot.domain.evaluation.dto.EvaluationDetails;
import com.slop.orot.domain.evaluation.dto.EvaluationInput;
import com.slop.orot.domain.evaluation.dto.LlmEvaluationResult;
import com.slop.orot.domain.evaluation.dto.LlmReviewResult;
import com.slop.orot.domain.evaluation.support.EvaluationPromptBuilder;
import com.slop.orot.domain.evaluation.support.EvaluationResultValidator;
import com.slop.orot.domain.evaluation.support.ReviewReason;
import com.slop.orot.infra.ai.StructuredChatClient;
import com.slop.orot.infra.ai.StructuredChatResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Optional;

/**
 * [EVAL-002~004] 기업 문제 풀이 하나를 1차 검토하고 평가한다.
 * LLM 답변을 기다리는 동안 DB 연결을 잡지 않도록 이 클래스에는 트랜잭션을 걸지 않는다.
 * */
@Slf4j
@Service
public class CompanyEvaluationService {

    private final EvaluationWriter evaluationWriter;
    private final EvaluationPromptBuilder evaluationPromptBuilder;
    private final EvaluationResultValidator evaluationResultValidator;
    private final StructuredChatClient structuredChatClient;
    private final String reviewModel;
    private final String evaluateModel;
    private final int maxRetries;

    public CompanyEvaluationService(
            EvaluationWriter evaluationWriter,
            EvaluationPromptBuilder evaluationPromptBuilder,
            EvaluationResultValidator evaluationResultValidator,
            StructuredChatClient structuredChatClient,
            @Value("${llm.models.company_review}") String reviewModel,
            @Value("${llm.models.company_evaluate}") String evaluateModel,
            @Value("${company.evaluation.max-retries}") int maxRetries) {
        this.evaluationWriter = evaluationWriter;
        this.evaluationPromptBuilder = evaluationPromptBuilder;
        this.evaluationResultValidator = evaluationResultValidator;
        this.structuredChatClient = structuredChatClient;
        this.reviewModel = reviewModel;
        this.evaluateModel = evaluateModel;
        this.maxRetries = maxRetries;
    }

    /**
     * 평가 하나를 처리한다. 평가할 차례(PENDING)가 아니면 넘어간다.
     * 1차 검토에서 걸리면 평가 모델을 부르지 않는다.
     * LLM 호출이나 답변 확인이 실패하면 실패 횟수를 늘리고 PENDING으로 두어 다음 차례에 다시 평가한다.
     *
     * @param evaluationId 평가 ID
     * */
    public void evaluate(Long evaluationId) {
        try {
            Optional<EvaluationInput> pending = evaluationWriter.loadPending(evaluationId);
            if (pending.isEmpty()) {
                return;
            }
            EvaluationInput input = pending.get();

            // 빈 답안은 LLM을 부르지 않고 거른다.
            if (!StringUtils.hasText(input.content())) {
                evaluationWriter.invalidate(evaluationId, feedbackFor(ReviewReason.EMPTY),
                        EvaluationDetails.ofReview(ReviewReason.EMPTY, "답안이 비어 있습니다."), null);
                return;
            }

            // [EVAL-002] 1차 검토
            StructuredChatResult<LlmReviewResult> review = structuredChatClient.call(reviewModel,
                    evaluationPromptBuilder.reviewSystem(), evaluationPromptBuilder.reviewUser(input),
                    LlmReviewResult.class);
            if (review.entity().rejected()) {
                ReviewReason reason = review.entity().reason();
                evaluationWriter.invalidate(evaluationId, feedbackFor(reason),
                        EvaluationDetails.ofReview(reason, review.entity().detail()), review.modelName());
                log.info("1차 검토에서 평가하지 않을 답안으로 걸렀습니다. evaluationId={}, reason={}", evaluationId, reason);
                return;
            }

            // [EVAL-003] 평가. 합격 여부는 코드가 판정한다.
            StructuredChatResult<LlmEvaluationResult> evaluation = structuredChatClient.call(evaluateModel,
                    evaluationPromptBuilder.evaluateSystem(), evaluationPromptBuilder.evaluateUser(input),
                    LlmEvaluationResult.class);
            LlmEvaluationResult result = evaluationResultValidator.validate(evaluation.entity());
            boolean passed = evaluationResultValidator.isPassed(result);

            // [EVAL-004] 저장
            evaluationWriter.complete(evaluationId, passed, result.companySummary(), result.participantFeedback(),
                    EvaluationDetails.ofItems(result.required(), result.disqualifying()), evaluation.modelName());
            log.info("기업 문제 풀이를 평가했습니다. evaluationId={}, passed={}", evaluationId, passed);
        } catch (RuntimeException e) {
            log.warn("기업 문제 풀이 평가에 실패했습니다. evaluationId={}", evaluationId, e);
            recordFailure(evaluationId);
        }
    }

    // 실패 기록까지 실패해도 평가 스레드가 죽지 않게 한다.
    private void recordFailure(Long evaluationId) {
        try {
            evaluationWriter.recordFailure(evaluationId, maxRetries);
        } catch (RuntimeException e) {
            log.warn("평가 실패를 기록하지 못했습니다. evaluationId={}", evaluationId, e);
        }
    }

    // 참여자에게 보여 줄 부적합 사유. 검토 모델의 설명은 참여자에게 내보내지 않는다.
    private static String feedbackFor(ReviewReason reason) {
        return switch (reason) {
            case EMPTY -> "답안에 평가할 내용이 없어 평가하지 않았어요.";
            case OFF_TOPIC -> "답안이 문제와 관련이 없어 평가하지 않았어요.";
            case INAPPROPRIATE -> "답안에 부적절한 표현이 있어 평가하지 않았어요.";
            case INJECTION -> "답안에 평가를 바꾸려는 지시가 있어 평가하지 않았어요.";
            case OK -> "답안을 평가하지 못했어요.";
        };
    }
}
