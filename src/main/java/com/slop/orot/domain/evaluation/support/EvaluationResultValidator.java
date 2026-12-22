package com.slop.orot.domain.evaluation.support;

import com.slop.orot.domain.evaluation.dto.DisqualifyingVerdict;
import com.slop.orot.domain.evaluation.dto.LlmEvaluationResult;
import com.slop.orot.domain.evaluation.dto.RequiredEvidence;
import com.slop.orot.domain.evaluation.dto.RequiredVerdict;
import com.slop.orot.infra.ai.LlmException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * [EVAL-003, 004] 평가 모델의 답변을 확인하고 합격 여부를 판정한다.
 * 기준에 있는 덩어리(필수, 탈락)마다 판정이 하나씩 있어야 하고, 기준에 없는 덩어리의 판정은 버린다.
 * 근거·인용·이유·요약·피드백은 합격 여부에 쓰지 않으므로, 비어 있어도 평가를 버리지 않고 빈 문자열로 둔다.
 * 합격 = 필수를 충족하고(필수가 없으면 통과), 탈락에 해당하지 않음(탈락이 없으면 통과).
 * */
@Slf4j
@Component
public class EvaluationResultValidator {

    /**
     * 답변을 확인하고 기준에 맞게 정리해 돌려준다. 기준에 없는 덩어리의 판정은 null로 둔다.
     *
     * @param result   평가 모델의 답변
     * @param criteria 코드가 나눈 기준 덩어리
     * @return 정리한 답변
     * @throws LlmException 기준에 있는 덩어리의 판정 값(met, triggered)이 없을 때
     * */
    public LlmEvaluationResult validate(LlmEvaluationResult result, EvaluationCriteria criteria) {
        RequiredVerdict required = null;
        if (StringUtils.hasText(criteria.required())) {
            RequiredVerdict r = result.required();
            if (r == null || r.met() == null) {
                throw new LlmException("평가 답변에 필수 기준 판정이 없거나 비어 있습니다.");
            }
            required = new RequiredVerdict(r.met(), cleanEvidences(r.evidences()),
                    textOrEmpty(r.reason(), "필수 기준 판정 이유"));
        }

        DisqualifyingVerdict disqualifying = null;
        if (StringUtils.hasText(criteria.disqualifying())) {
            DisqualifyingVerdict d = result.disqualifying();
            if (d == null || d.triggered() == null) {
                throw new LlmException("평가 답변에 탈락 기준 판정이 없거나 비어 있습니다.");
            }
            disqualifying = new DisqualifyingVerdict(d.triggered(), textOrEmpty(d.quote(), null),
                    textOrEmpty(d.reason(), "탈락 기준 판정 이유"));
        }

        return new LlmEvaluationResult(required, disqualifying,
                textOrEmpty(result.companySummary(), "기업용 요약"),
                textOrEmpty(result.participantFeedback(), "참여자 피드백"));
    }

    public boolean isPassed(LlmEvaluationResult result) {
        boolean met = result.required() == null || result.required().met();
        boolean triggered = result.disqualifying() != null && result.disqualifying().triggered();
        return met && !triggered;
    }

    // 조건 이름과 인용이 모두 빈 근거는 보여 줄 것이 없어 버린다. 하나만 비었으면 남긴다.
    private static List<RequiredEvidence> cleanEvidences(List<RequiredEvidence> evidences) {
        return evidences.stream()
                .filter(Objects::nonNull)
                .map(e -> new RequiredEvidence(textOrEmpty(e.point(), null), textOrEmpty(e.quote(), null)))
                .filter(e -> !e.point().isEmpty() || !e.quote().isEmpty())
                .toList();
    }

    // 답변 형식(JSON schema)은 빈 문자열을 막지 못한다. 인용은 비어도 정상일 수 있어 이름 없이 부르고 로그를 남기지 않는다.
    private static String textOrEmpty(String text, String nameToLog) {
        if (StringUtils.hasText(text)) {
            return text;
        }
        if (nameToLog != null) {
            log.warn("평가 답변의 {}이(가) 비어 있습니다.", nameToLog);
        }
        return "";
    }
}
