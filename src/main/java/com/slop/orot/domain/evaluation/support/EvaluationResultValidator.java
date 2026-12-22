package com.slop.orot.domain.evaluation.support;

import com.slop.orot.domain.evaluation.dto.DisqualifyingVerdict;
import com.slop.orot.domain.evaluation.dto.LlmEvaluationResult;
import com.slop.orot.domain.evaluation.dto.RequiredVerdict;
import com.slop.orot.infra.ai.LlmException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * [EVAL-003, 004] 평가 모델의 답변을 확인하고 합격 여부를 판정한다.
 * 기준에 있는 덩어리(필수, 탈락)마다 판정이 하나씩 있어야 하고, 기준에 없는 덩어리의 판정은 버린다.
 * 판정 이유는 합격 여부에 쓰지 않으므로, 비어 있으면 평가를 버리지 않고 기본 문구를 넣는다.
 * 합격 = 필수를 충족하고(필수가 없으면 통과), 탈락에 해당하지 않음(탈락이 없으면 통과).
 * */
@Slf4j
@Component
public class EvaluationResultValidator {

    // 답변 형식(JSON schema)은 빈 문자열을 막지 못해, 모델이 이유를 비워 보낼 때가 있다.
    static final String EMPTY_REASON = "AI가 판단 이유를 적지 않았어요.";

    /**
     * 답변을 확인하고 기준에 맞게 정리해 돌려준다. 기준에 없는 덩어리의 판정은 null로 둔다.
     *
     * @param result   평가 모델의 답변
     * @param criteria 코드가 나눈 기준 덩어리
     * @return 정리한 답변
     * @throws LlmException 판정 값·요약·피드백이 비었을 때
     * */
    public LlmEvaluationResult validate(LlmEvaluationResult result, EvaluationCriteria criteria) {
        RequiredVerdict required = null;
        if (StringUtils.hasText(criteria.required())) {
            RequiredVerdict r = result.required();
            if (r == null || r.met() == null) {
                throw new LlmException("평가 답변에 필수 기준 판정이 없거나 비어 있습니다.");
            }
            required = new RequiredVerdict(r.met(), nullToEmpty(r.quote()), reasonOrDefault(r.reason(), "필수"));
        }

        DisqualifyingVerdict disqualifying = null;
        if (StringUtils.hasText(criteria.disqualifying())) {
            DisqualifyingVerdict d = result.disqualifying();
            if (d == null || d.triggered() == null) {
                throw new LlmException("평가 답변에 탈락 기준 판정이 없거나 비어 있습니다.");
            }
            disqualifying = new DisqualifyingVerdict(d.triggered(), nullToEmpty(d.quote()),
                    reasonOrDefault(d.reason(), "탈락"));
        }

        if (!StringUtils.hasText(result.companySummary())) {
            throw new LlmException("평가 답변에 기업용 요약이 없습니다.");
        }
        if (!StringUtils.hasText(result.participantFeedback())) {
            throw new LlmException("평가 답변에 참여자 피드백이 없습니다.");
        }
        return new LlmEvaluationResult(required, disqualifying, result.companySummary(), result.participantFeedback());
    }

    public boolean isPassed(LlmEvaluationResult result) {
        boolean met = result.required() == null || result.required().met();
        boolean triggered = result.disqualifying() != null && result.disqualifying().triggered();
        return met && !triggered;
    }

    private static String reasonOrDefault(String reason, String section) {
        if (StringUtils.hasText(reason)) {
            return reason;
        }
        log.warn("평가 답변의 {} 기준 판정 이유가 비어 있어 기본 문구를 넣습니다.", section);
        return EMPTY_REASON;
    }

    private static String nullToEmpty(String text) {
        return text == null ? "" : text;
    }
}
