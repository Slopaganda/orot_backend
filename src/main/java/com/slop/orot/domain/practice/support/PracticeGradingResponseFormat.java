package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeGradingResult;
import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.ConditionCheck;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LLM이 내야 하는 채점 답변의 모양을 정하고, 그 답변을 판정으로 바꾼다.
 * 모양은 JSON 스키마로 만들어 LLM 서버에 넘긴다. LLM 서버는 그 모양에 맞는 글자만 내보내므로
 * 괄호가 깨지거나 항목과 조건이 빠진 답이 나오지 않는다.
 * 답변의 모양은 이렇다. 항목 ID와 조건 번호는 값이 아니라 이름에 들어간다.
 * {"analysis":"...", "item_1":{"met":true,"reason":"..."},
 *  "item_2":{"check_1":{"met":true,"evidence":["..."]},"check_2":{...},"reason":"..."}, "summary":"..."}
 * 판정이 평가 항목과 맞는지, 인용이 답안에 있는지는 점수를 계산할 때 확인한다.
 * */
@Component
@RequiredArgsConstructor
public class PracticeGradingResponseFormat {

    private static final String ANALYSIS = "analysis";
    private static final String ITEM_PREFIX = "item_";
    private static final String CHECK_PREFIX = "check_";
    private static final String MET = "met";
    private static final String EVIDENCE = "evidence";
    private static final String REASON = "reason";
    private static final String SUMMARY = "summary";

    // 참여자에게 보이는 글(판정 이유, 총평)이 "..." 같은 빈 글로 오지 않도록
    // 글자나 숫자로 시작하는 10자 이상의 한 줄만 받는다.
    // 큰따옴표와 역슬래시는 JSON 문자열을 깨뜨릴 수 있어 막는다.
    private static final String TEXT_PATTERN = "^[가-힣A-Za-z0-9'(\\[][^\\n\\r\"\\\\]{9,}$";

    private final JsonMapper jsonMapper;

    /**
     * 문제의 평가 항목에 맞춘 답변 모양(JSON 스키마)을 만든다.
     * FIND 항목은 met과 reason을, JUDGE 항목은 조건마다 check_번호(met, evidence)와 reason을 갖는다.
     * 맨 앞의 analysis는 LLM이 판정하기 전에 따져 보는 칸이고 저장하지 않는다.
     *
     * @param practiceCriteriaList 문제의 평가 항목
     * @return LLM 서버에 넘길 JSON 스키마
     * */
    public Map<String, Object> schema(List<PracticeCriteria> practiceCriteriaList) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(ANALYSIS, Map.of("type", "string"));

        for (PracticeCriteria practiceCriteria : practiceCriteriaList) {
            properties.put(ITEM_PREFIX + practiceCriteria.getPracticeCriteriaId(), itemSchema(practiceCriteria));
        }

        properties.put(SUMMARY, textSchema());

        return objectSchema(properties);
    }

    /**
     * LLM 답변에서 항목별 판정과 총평을 읽는다.
     *
     * @param content LLM이 쓴 답변 글
     * @return 항목별 판정과 총평
     * @throws IllegalArgumentException 답변이 JSON이 아니거나, 항목별 판정이나 충족 여부가 없거나, 항목 ID나 조건 번호를 읽을 수 없을 때
     * */
    public PracticeGradingResult parse(String content) {
        JsonNode root = read(content);

        List<PracticeJudgment> practiceJudgments = new ArrayList<>();
        for (Map.Entry<String, JsonNode> property : root.properties()) {
            if (property.getKey().startsWith(ITEM_PREFIX)) {
                practiceJudgments.add(toJudgment(property.getKey(), property.getValue()));
            }
        }

        if (practiceJudgments.isEmpty()) {
            throw new IllegalArgumentException("채점 답변에 항목별 판정이 없습니다.");
        }

        return new PracticeGradingResult(practiceJudgments, text(root.get(SUMMARY)));
    }

    private Map<String, Object> itemSchema(PracticeCriteria practiceCriteria) {
        Map<String, Object> properties = new LinkedHashMap<>();

        if (practiceCriteria.getItemType() == CriteriaType.FIND) {
            properties.put(MET, Map.of("type", "boolean"));
        } else {
            for (int no = 1; no <= practiceCriteria.getConditions().size(); no++) {
                properties.put(CHECK_PREFIX + no, checkSchema());
            }
        }

        properties.put(REASON, textSchema());

        return objectSchema(properties);
    }

    private Map<String, Object> checkSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(MET, Map.of("type", "boolean"));
        properties.put(EVIDENCE, Map.of("type", "array", "items", Map.of("type", "string")));

        return objectSchema(properties);
    }

    private Map<String, Object> textSchema() {
        return Map.of("type", "string", "pattern", TEXT_PATTERN);
    }

    // 적힌 순서대로 모든 값을 반드시 내고, 적히지 않은 값은 내지 못하게 한다.
    private Map<String, Object> objectSchema(Map<String, Object> properties) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.copyOf(properties.keySet()));
        schema.put("additionalProperties", false);

        return schema;
    }

    // JSON 앞뒤에 다른 글이 붙어 오는 경우에 대비해 첫 { 부터 마지막 } 까지만 읽는다.
    private JsonNode read(String content) {
        int start = content == null ? -1 : content.indexOf('{');
        int end = content == null ? -1 : content.lastIndexOf('}');

        if (start < 0 || end < start) {
            throw new IllegalArgumentException("채점 답변에서 JSON을 찾을 수 없습니다.");
        }

        try {
            return jsonMapper.readTree(content.substring(start, end + 1));
        } catch (JacksonException e) {
            throw new IllegalArgumentException("채점 답변을 JSON으로 읽을 수 없습니다.", e);
        }
    }

    private PracticeJudgment toJudgment(String name, JsonNode item) {
        Long practiceCriteriaId = numberIn(name, ITEM_PREFIX, "채점 답변의 항목 ID를 읽을 수 없습니다.");

        List<ConditionCheck> checks = new ArrayList<>();
        for (Map.Entry<String, JsonNode> property : item.properties()) {
            if (property.getKey().startsWith(CHECK_PREFIX)) {
                long no = numberIn(property.getKey(), CHECK_PREFIX, "채점 답변의 조건 번호를 읽을 수 없습니다.");
                JsonNode check = property.getValue();

                checks.add(new ConditionCheck((int) no, booleanIn(check), texts(check.get(EVIDENCE))));
            }
        }

        // 조건별 결과가 없으면 FIND 항목이다. JUDGE 항목의 충족 여부는 조건별 결과로만 본다.
        return new PracticeJudgment(practiceCriteriaId, checks.isEmpty() ? booleanIn(item) : isTrue(item.get(MET)),
                checks.isEmpty() ? null : checks, text(item.get(REASON)));
    }

    private long numberIn(String name, String prefix, String message) {
        try {
            return Long.parseLong(name.substring(prefix.length()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(message, e);
        }
    }

    // 충족 여부가 빠졌는데 불충족으로 읽으면 채점이 끝난 것으로 저장되어 다시 채점할 수 없다. 읽지 않고 다시 받게 한다.
    private boolean booleanIn(JsonNode node) {
        JsonNode met = node == null ? null : node.get(MET);
        if (met == null || !met.isBoolean()) {
            throw new IllegalArgumentException("채점 답변에 충족 여부(met)가 없습니다.");
        }

        return met.booleanValue();
    }

    private boolean isTrue(JsonNode node) {
        return node != null && node.isBoolean() && node.booleanValue();
    }

    private String text(JsonNode node) {
        return node != null && node.isString() ? node.stringValue() : null;
    }

    private List<String> texts(JsonNode node) {
        List<String> texts = new ArrayList<>();

        if (node != null && node.isArray()) {
            for (JsonNode element : node) {
                if (element.isString()) {
                    texts.add(element.stringValue());
                }
            }
        }

        return texts;
    }
}
