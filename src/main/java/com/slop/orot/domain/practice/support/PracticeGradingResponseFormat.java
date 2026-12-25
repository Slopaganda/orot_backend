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
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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

    // 참여자에게 보이는 글(판정 이유, 총평)은 한글, 영문, 숫자, 자주 쓰는 기호로 된 한 줄이고 "요."나 "다."로 끝나야 한다.
    // 한자나 일본어가 섞이거나, 줄임표로 때우거나, 문장 중간에 끊긴 글을 받지 않는다.
    // 한자를 막으면 "사실을-policy"처럼 한글에 영어를 붙여 쓰기도 해서, 한글에 바로 붙은 영어 낱말과 붙임표도 막는다.
    // 큰따옴표와 역슬래시는 JSON 문자열을 깨뜨릴 수 있어 막는다.
    // "방식을 adopted하고"처럼 한국어 자리에 영어를 쓰기도 해서, 영어 낱말은 LLM이 받은 글에 있는 것만 쓰게 한다.
    // SQL, UTC처럼 대문자로만 된 말과 60kg, 300ms처럼 숫자에 붙은 단위는 받은 글에 없어도 쓸 수 있다.
    // 길이를 정하지 않으면 판정 이유에 생각을 끝없이 적다가 답변이 잘린다. 띄어쓰기나 기호로 나뉜 토막을 90개까지, 300자쯤 쓰게 한다.
    // maxLength로 길이를 정하면 받은 글에 긴 영어 낱말이 있을 때 LLM 서버가 이 모양을 다루지 못해 채점이 실패한다.
    private static final String TEXT_PATTERN = "^WORD?"
            + "(?:[가-힣ㄱ-ㅎ]{0,20}(?:[ ,:;!?'`()\\[\\]{}<>=+*/%~#@&|$^·×÷→≥≤]WORD?|[.](?:WORD|[ )']WORD?))|[가-힣ㄱ-ㅎ]{1,20}[A-Z0-9]{1,20}){2,90}"
            + "[가-힣]{0,20}[요다][.]$";
    private static final String COMMON_WORD = "[A-Z0-9_-]{1,40}|[0-9]{1,20}[A-Za-z]{1,3}";
    private static final String ANY_WORD = "[A-Za-z0-9_-]{1,40}";
    private static final Pattern ENGLISH_WORD = Pattern.compile("[A-Za-z0-9_-]*[a-z][A-Za-z0-9_-]*");
    // 낱말이 이보다 많으면 답변 모양이 너무 커지므로 아무 낱말이나 쓰게 한다
    private static final int MAX_WORD_COUNT = 300;
    private static final int MAX_WORD_LENGTH = 40;

    // 따져 보는 글이 끝없이 길어져 답변이 잘리는 것을 막는다
    private static final int ANALYSIS_MAX_LENGTH = 1000;
    // 따져 보는 칸을 "..."로 비우면 못 한 생각을 판정 이유에 적는다. 그래서 점으로 시작하지 못하게 한다
    private static final String ANALYSIS_PATTERN = "^[^.…][\\s\\S]*$";

    // 답안을 문장으로 나누는 곳: 줄이 바뀌거나, 마침표 같은 문장 끝 기호 뒤에 공백이 올 때
    // 줄 맨 앞의 "1." 같은 번호 뒤에서는 나누지 않는다. 번호만 떼어 내면 LLM이 문장 대신 번호를 근거로 고른다
    private static final Pattern SENTENCE_BOUNDARY =
            Pattern.compile("\\R+|(?<=[.!?])(?<!^[ \\t]{0,10}\\d{1,2}[.])\\s+", Pattern.MULTILINE);
    // 마침표 없이 길게 쓴 글은 200자 안에서 띄어쓰기로 나눈다. 통째로 옮겨 적으면 답변이 최대 길이에서 잘린다
    private static final Pattern SENTENCE_PIECE = Pattern.compile("\\S.{0,198}\\S(?!\\S)|\\S{1,200}");
    private static final int MAX_EVIDENCE_COUNT = 3;

    // 줄임표로 때운 글, 채점 답변의 이름이나 생각이 섞인 글, 지시문을 그대로 옮긴 글
    private static final Pattern BROKEN_TEXT = Pattern.compile(
            "\\.\\.\\.|…|\\b(?:met|evidence|check_\\d+|item_\\d+)\\b\\s*(?::|=|[을를은는이가])"
                    + "|\\b(?:FIND|JUDGE)\\b|\\bHmm\\b|~해?요?체|3문장 이내|잘한 점과 놓친 점을 함께 담");

    private final JsonMapper jsonMapper;

    /**
     * 문제의 평가 항목에 맞춘 답변 모양(JSON 스키마)을 만든다.
     * FIND 항목은 met과 reason을, JUDGE 항목은 조건마다 check_번호(met, evidence)와 reason을 갖는다.
     * 맨 앞의 analysis는 LLM이 판정하기 전에 따져 보는 칸이고 저장하지 않는다.
     *
     * 답안에 정답 값이 없는 FIND 항목은 met과 reason을 정해진 값으로만 낼 수 있다.
     * JUDGE 항목의 evidence는 답안에 있는 문장 중에서만 고를 수 있다.
     * 판정 이유와 총평의 영어 낱말은 userPrompt에 있는 것만 쓸 수 있다. 낱말이 너무 많으면 막지 않는다.
     *
     * @param practiceCriteriaList 문제의 평가 항목
     * @param answer 참여자의 답안
     * @param userPrompt LLM에 보낼 입력. 문제와 평가 항목, 답안이 들어 있다
     * @return LLM 서버에 넘길 JSON 스키마
     * */
    public Map<String, Object> schema(List<PracticeCriteria> practiceCriteriaList, String answer, String userPrompt) {
        Map<String, Object> textSchema = textSchema(userPrompt);

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(ANALYSIS, Map.of("type", "string", "pattern", ANALYSIS_PATTERN, "maxLength", ANALYSIS_MAX_LENGTH));

        for (PracticeCriteria practiceCriteria : practiceCriteriaList) {
            properties.put(ITEM_PREFIX + practiceCriteria.getPracticeCriteriaId(), itemSchema(practiceCriteria, answer, textSchema));
        }

        properties.put(SUMMARY, textSchema);

        return objectSchema(properties);
    }

    /**
     * LLM 답변에서 항목별 판정과 총평을 읽는다.
     *
     * @param content LLM이 쓴 답변 글
     * @return 항목별 판정과 총평
     * @throws IllegalArgumentException 답변이 JSON이 아니거나, 항목별 판정이나 충족 여부가 없거나, 항목 ID나 조건 번호를 읽을 수 없거나, 참여자에게 보일 글이 깨졌을 때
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

        return new PracticeGradingResult(practiceJudgments, displayText(root.get(SUMMARY)));
    }

    private Map<String, Object> itemSchema(PracticeCriteria practiceCriteria, String answer, Map<String, Object> textSchema) {
        Map<String, Object> properties = new LinkedHashMap<>();

        if (practiceCriteria.getItemType() == CriteriaType.FIND) {
            // 답안에 없는 값을 LLM이 비슷한 값(40만과 40,000)과 헷갈려 찾았다고 쓰지 못하게 한다
            if (!PracticeAnswerValueMatcher.contains(practiceCriteria.getExpectedValue(), answer)) {
                properties.put(MET, Map.of("type", "boolean", "enum", List.of(false)));
                properties.put(REASON, Map.of("type", "string", "enum", List.of(PracticeScoreCalculator.VALUE_NOT_FOUND_REASON)));

                return objectSchema(properties);
            }

            properties.put(MET, Map.of("type", "boolean"));
        } else {
            List<String> sentences = sentencesOf(answer);
            for (int no = 1; no <= practiceCriteria.getConditions().size(); no++) {
                properties.put(CHECK_PREFIX + no, checkSchema(sentences));
            }
        }

        properties.put(REASON, textSchema);

        return objectSchema(properties);
    }

    // LLM이 답안의 문장을 바꿔 적으면 인용이 답안에 없다고 보아, 맞는 답도 점수를 잃는다. 그래서 답안의 문장을 골라 쓰게 한다.
    // 충족이라고 하면서 근거를 비워 두면 미충족으로 바뀌므로, 충족이면 문장을 하나 이상 고르게 한다.
    private Map<String, Object> checkSchema(List<String> sentences) {
        return Map.of("anyOf", List.of(checkSchema(true, 1, sentences), checkSchema(false, 0, sentences)));
    }

    private Map<String, Object> checkSchema(boolean met, int minEvidenceCount, List<String> sentences) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(MET, Map.of("type", "boolean", "enum", List.of(met)));
        properties.put(EVIDENCE, Map.of("type", "array", "minItems", minEvidenceCount, "maxItems", MAX_EVIDENCE_COUNT,
                "items", Map.of("type", "string", "enum", sentences)));

        return objectSchema(properties);
    }

    private List<String> sentencesOf(String answer) {
        return SENTENCE_BOUNDARY.splitAsStream(answer)
                .flatMap(sentence -> SENTENCE_PIECE.matcher(sentence).results())
                .map(MatchResult::group)
                .distinct()
                .toList();
    }

    private Map<String, Object> textSchema(String userPrompt) {
        List<String> words = ENGLISH_WORD.matcher(userPrompt).results()
                .map(MatchResult::group)
                .filter(word -> word.length() <= MAX_WORD_LENGTH)
                .distinct()
                .collect(Collectors.toCollection(ArrayList::new));

        String allowedWord = ANY_WORD;
        if (words.size() <= MAX_WORD_COUNT) {
            words.add(COMMON_WORD);
            allowedWord = String.join("|", words);
        }

        return Map.of("type", "string", "pattern", TEXT_PATTERN.replace("WORD", "(?:" + allowedWord + ")"));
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
                checks.isEmpty() ? null : checks, displayText(item.get(REASON)));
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

    // 깨진 글은 판정도 제대로 하지 않았을 가능성이 높아, 고쳐 쓰지 않고 답변을 다시 받게 한다.
    private String displayText(JsonNode node) {
        String text = text(node);
        if (text != null && BROKEN_TEXT.matcher(text).find()) {
            throw new IllegalArgumentException("채점 답변에 참여자에게 보여 줄 수 없는 글이 있습니다.");
        }

        return text;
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
