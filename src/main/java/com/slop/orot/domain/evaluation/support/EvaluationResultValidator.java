package com.slop.orot.domain.evaluation.support;

import com.slop.orot.domain.evaluation.dto.DisqualifyingItem;
import com.slop.orot.domain.evaluation.dto.LlmEvaluationResult;
import com.slop.orot.domain.evaluation.dto.RequiredItem;
import com.slop.orot.infra.ai.LlmException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * [EVAL-003, 004] 평가 모델의 답변을 기업 기준과 맞춰 보고 합격 여부를 판정한다.
 * 코드가 나눈 기준 항목마다 판정이 정확히 하나씩 있어야 한다. 빠지거나 겹치거나 모르는 번호가 있으면 예외를 던져 다시 평가한다.
 * 합격 = 필수 항목을 모두 충족하고, 탈락 항목에 하나도 해당하지 않음.
 * */
@Component
public class EvaluationResultValidator {

    // 참여자 피드백에 기준 문장이 이 글자 수(공백·문장부호 제외) 이상 그대로 들어가면 기준이 드러난 것으로 본다.
    private static final int CRITERIA_LEAK_LENGTH = 15;
    // 이보다 짧은 기준 항목은 "원인 분석"처럼 피드백에 자연스럽게 나올 말이라 검사하지 않는다.
    // 이 길이부터 15자 미만인 항목은 항목 전체가 피드백에 들어 있는지 본다.
    private static final int MIN_SHORT_ITEM_LENGTH = 5;

    /**
     * 답변을 확인하고, 항목 내용은 모델이 쓴 문장 대신 기업 기준 원문으로 바꿔 기준 순서대로 돌려준다.
     * 판정할 항목이 없는 목록은 null이어도 빈 목록으로 받는다. 판정할 항목이 있는데 목록이 없으면 거부한다.
     *
     * @param result   평가 모델의 답변
     * @param criteria 코드가 나눈 기준 항목
     * @return 기준 순서로 정리한 답변
     * @throws LlmException 판정이 빠졌거나 겹치거나, 판정 값·이유·요약·피드백이 비었거나, 피드백에 기준 문장이 들어갔을 때
     * */
    public LlmEvaluationResult validate(LlmEvaluationResult result, EvaluationCriteria criteria) {
        List<RequiredItem> required = new ArrayList<>();
        Map<String, RequiredItem> requiredById = indexById(result.required(), criteria.required().size(),
                "필수", RequiredItem::id);
        for (int i = 0; i < criteria.required().size(); i++) {
            String id = EvaluationCriteria.requiredId(i);
            RequiredItem item = requiredById.get(id);
            if (item == null || item.met() == null || !StringUtils.hasText(item.reason())) {
                throw new LlmException("평가 답변에 필수 항목 " + id + "의 판정이 없거나 비어 있습니다.");
            }
            required.add(new RequiredItem(id, criteria.required().get(i), item.met(),
                    nullToEmpty(item.quote()), item.reason()));
        }

        List<DisqualifyingItem> disqualifying = new ArrayList<>();
        Map<String, DisqualifyingItem> disqualifyingById = indexById(result.disqualifying(),
                criteria.disqualifying().size(), "탈락", DisqualifyingItem::id);
        for (int i = 0; i < criteria.disqualifying().size(); i++) {
            String id = EvaluationCriteria.disqualifyingId(i);
            DisqualifyingItem item = disqualifyingById.get(id);
            if (item == null || item.triggered() == null || !StringUtils.hasText(item.reason())) {
                throw new LlmException("평가 답변에 탈락 항목 " + id + "의 판정이 없거나 비어 있습니다.");
            }
            disqualifying.add(new DisqualifyingItem(id, criteria.disqualifying().get(i), item.triggered(),
                    nullToEmpty(item.quote()), item.reason()));
        }

        if (!StringUtils.hasText(result.companySummary()) || !StringUtils.hasText(result.participantFeedback())) {
            throw new LlmException("평가 답변에 요약이나 피드백이 없습니다.");
        }
        if (leaksCriteria(result.participantFeedback(), criteria)) {
            throw new LlmException("참여자 피드백에 평가 기준 문장이 들어 있습니다.");
        }
        return new LlmEvaluationResult(List.copyOf(required), List.copyOf(disqualifying),
                result.companySummary(), result.participantFeedback());
    }

    public boolean isPassed(LlmEvaluationResult result) {
        boolean allMet = result.required().stream().allMatch(RequiredItem::met);
        boolean noneTriggered = result.disqualifying().stream().noneMatch(DisqualifyingItem::triggered);
        return allMet && noneTriggered;
    }

    // 번호별로 모은다. 판정할 항목이 있는데 목록이 없거나, 번호가 겹치거나, 모르는 번호가 있으면 거부한다.
    private static <T> Map<String, T> indexById(List<T> items, int expectedSize, String kind,
                                                Function<T, String> idOf) {
        if (items == null) {
            if (expectedSize > 0) {
                throw new LlmException("평가 답변에 " + kind + " 항목 목록이 없습니다.");
            }
            return Map.of();
        }
        Map<String, T> byId = new HashMap<>();
        for (T item : items) {
            String id = item == null ? null : idOf.apply(item);
            if (id == null || byId.put(id.trim().toUpperCase(Locale.ROOT), item) != null) {
                throw new LlmException("평가 답변의 " + kind + " 항목 번호가 비었거나 겹칩니다.");
            }
        }
        if (byId.size() != expectedSize) {
            throw new LlmException("평가 답변의 " + kind + " 항목 수가 기준과 다릅니다. 기준="
                    + expectedSize + ", 답변=" + byId.size());
        }
        return byId;
    }

    private static boolean leaksCriteria(String feedback, EvaluationCriteria criteria) {
        String compactFeedback = compact(feedback);
        return Stream.of(criteria.required(), criteria.disqualifying(), criteria.guidelines())
                .flatMap(List::stream)
                .map(EvaluationResultValidator::compact)
                .filter(text -> text.length() >= MIN_SHORT_ITEM_LENGTH)
                .anyMatch(text -> {
                    if (text.length() < CRITERIA_LEAK_LENGTH) {
                        return compactFeedback.contains(text);
                    }
                    for (int start = 0; start + CRITERIA_LEAK_LENGTH <= text.length(); start++) {
                        if (compactFeedback.contains(text.substring(start, start + CRITERIA_LEAK_LENGTH))) {
                            return true;
                        }
                    }
                    return false;
                });
    }

    // 공백과 문장부호를 지워 띄어쓰기나 마침표만 바꾼 경우도 같은 문장으로 본다.
    private static String compact(String text) {
        return text.replaceAll("[\\s\\p{Punct}·“”‘’「」『』]", "");
    }

    private static String nullToEmpty(String text) {
        return text == null ? "" : text;
    }
}
