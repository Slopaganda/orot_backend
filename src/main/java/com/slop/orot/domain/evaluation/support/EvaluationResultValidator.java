package com.slop.orot.domain.evaluation.support;

import com.slop.orot.domain.evaluation.dto.DisqualifyingItem;
import com.slop.orot.domain.evaluation.dto.LlmEvaluationResult;
import com.slop.orot.domain.evaluation.dto.RequiredItem;
import com.slop.orot.infra.ai.LlmException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * [EVAL-003, 004] 평가 모델의 답변을 확인하고 합격 여부를 판정한다.
 * 합격 = 필수 항목을 모두 충족하고, 탈락 항목에 하나도 해당하지 않음.
 * */
@Component
public class EvaluationResultValidator {

    /**
     * 쓸 수 없는 답변이면 예외를 던져 다시 평가하게 한다. 탈락 항목이 빠졌으면 빈 목록으로 채운다.
     *
     * @param result 평가 모델의 답변
     * @return 탈락 항목 목록이 채워진 답변
     * @throws LlmException 필수 항목이 없거나, 판정 값·요약이 비어 있을 때
     * */
    public LlmEvaluationResult validate(LlmEvaluationResult result) {
        if (result.required() == null || result.required().isEmpty()) {
            throw new LlmException("평가 답변에 필수 항목이 없습니다.");
        }
        for (RequiredItem item : result.required()) {
            if (item == null || !StringUtils.hasText(item.item()) || item.met() == null) {
                throw new LlmException("평가 답변의 필수 항목 판정이 비어 있습니다.");
            }
        }
        List<DisqualifyingItem> disqualifying = result.disqualifying() == null ? List.of() : result.disqualifying();
        for (DisqualifyingItem item : disqualifying) {
            if (item == null || !StringUtils.hasText(item.item()) || item.triggered() == null) {
                throw new LlmException("평가 답변의 탈락 항목 판정이 비어 있습니다.");
            }
        }
        if (!StringUtils.hasText(result.companySummary()) || !StringUtils.hasText(result.participantFeedback())) {
            throw new LlmException("평가 답변에 요약이나 피드백이 없습니다.");
        }
        return new LlmEvaluationResult(result.required(), disqualifying,
                result.companySummary(), result.participantFeedback());
    }

    public boolean isPassed(LlmEvaluationResult result) {
        boolean allMet = result.required().stream().allMatch(item -> item.met());
        boolean noneTriggered = result.disqualifying().stream().noneMatch(item -> item.triggered());
        return allMet && noneTriggered;
    }
}
