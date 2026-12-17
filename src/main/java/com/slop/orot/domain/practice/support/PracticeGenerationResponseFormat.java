package com.slop.orot.domain.practice.support;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeClueDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeCriteriaDraft;
import com.slop.orot.domain.practice.entity.CriteriaType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * LLM이 내야 하는 문제 생성 답변의 모양(JSON 스키마)을 정하고, 그 답변을 초안으로 읽는다.
 * 지시문에 적힌 이름(plan, title, background, materials, clues, formulas, find_items, judge_items 등)은 여기서 정한 모양과 같아야 한다.
 *
 * LLM은 개수를 세는 데 약해서(qwen4에서 조건 1개짜리 JUDGE, 값이 빈 FIND가 계속 나왔다)
 * FIND와 JUDGE 항목을 따로 받고 개수와 최소 길이를 스키마로 정한다. LLM 서버는 이 모양을 벗어난 글자를 내지 못한다.
 * 배점은 LLM이 정한 중요도로 코드가 나눈다. 스키마로 막을 수 없는 나머지 규칙은 PracticeProblemDraftValidator가 확인한다.
 * */
@Component
@RequiredArgsConstructor
public class PracticeGenerationResponseFormat {

    // 생각 단계가 있는 모델(qwen4)은 답변 모양을 정해 주면 생각을 첫 글 칸에 쏟아 넣는다.
    // 그래서 맨 앞에 생각할 자리(plan)를 두고, 짧게 "..."만 쓰고 넘어가지 못하게 최소 길이를 정한다.
    private static final int MIN_PLAN_LENGTH = 600;
    // 끝을 정하지 않으면 plan에서 생각을 멈추지 않고 최대 토큰까지 쓴다(qwen4에서 12000토큰). 글자 수로 끊는다.
    private static final int MAX_PLAN_LENGTH = 3000;
    // 글 칸마다 최대 길이도 정한다. 정하지 않으면 한 칸에서 글을 멈추지 않아 최대 토큰에서 잘리는 일이 있었다.
    private static final int MIN_TITLE_LENGTH = 5;
    private static final int MAX_TITLE_LENGTH = 60;
    private static final int MIN_REQUIREMENT_LENGTH = 30;
    // 배경과 자료를 합친 글은 4,000자 안이어야 한다(PracticeProblemDraftValidator). 8회차 시험에서 4,400~5,500자로 넘친 일이 잦았다.
    private static final int MAX_BACKGROUND_LENGTH = 600;
    private static final int MAX_MATERIAL_LENGTH = 700;
    // 개수 제한 가운데 private이 아닌 것은 형식 검증(PracticeProblemDraftValidator)이 같은 값으로 한 번 더 센다.
    static final int MIN_MATERIALS = 3;
    static final int MAX_MATERIALS = 5;
    private static final int MAX_REQUIREMENT_LENGTH = 1000;
    private static final int MIN_QUOTE_LENGTH = 2;
    private static final int MAX_QUOTE_LENGTH = 200;
    private static final int MIN_SENTENCE_LENGTH = 8;
    private static final int MAX_SENTENCE_LENGTH = 300;
    private static final int MIN_CLUES = 1;
    static final int MAX_CLUES = 4;
    private static final int MIN_FORMULAS = 1;
    static final int MAX_FORMULAS = 6;
    static final int MIN_FIND_ITEMS = 1;
    static final int MAX_FIND_ITEMS = 2;
    static final int MIN_JUDGE_ITEMS = 2;
    static final int MAX_JUDGE_ITEMS = 4;
    private static final int MIN_CONDITIONS = 2;
    private static final int MAX_CONDITIONS = 5;
    // LLM은 배점 합계를 100으로 맞추지 못했다(qwen4 시험 4건 중 3건이 120~150점). 그래서 LLM은 항목의 중요도(1~5)만 정하고,
    // 배점은 코드가 중요도에 비례해 5점 단위로 나눠 합계 100을 맞춘다.
    private static final List<Integer> WEIGHTS = List.of(1, 2, 3, 4, 5);
    private static final int TOTAL_SCORE = 100;
    private static final int SCORE_UNIT = 5;

    // 계산식은 "식 관계 식" 한 가지 모양만 받는다. 숫자, 연산 기호, 괄호, %만 쓰고 관계 기호는 하나만 쓴다.
    // "..."나 설명 글, "a = b < c"처럼 관계를 이어 쓴 식을 막는다.
    private static final String EXPRESSION = "[-(0-9][0-9 ,.%+*/×÷()-]*";
    // 오른쪽 식은 숫자 하나("84 > 4")이거나, 숫자·닫는 괄호·%로 끝나는 식이다.
    private static final String RIGHT_EXPRESSION = "(?:[0-9]|" + EXPRESSION + "[0-9)%])";
    private static final String FORMULA_PATTERN = "^" + EXPRESSION + "(=|!=|<|>|<=|>=) *" + RIGHT_EXPRESSION + "$";

    // FIND 정답 값은 자료 속 숫자, 시각, 날짜, 버전 하나만 받는다. 단위나 설명을 붙이지 못하게 한다.
    // 6회차 시험에서 "17965, 22480, 9612", "사파리 38.2%", "30초"처럼 여러 값이나 설명을 붙여 자료와 맞지 않는 일이 가장 많았다.
    // 날짜 뒤에 시각을 붙인 값("2024-03-11 14:20")만 띄어쓰기를 허용한다. "68, 41"처럼 두 값을 이어 쓰지 못하게 한다.
    private static final String VALUE_PATTERN = "^-?[0-9][0-9,.:%/-]{0,18}( [0-9]{1,2}:[0-9]{2}(:[0-9]{2})?)?$";
    private static final Pattern SINGLE_VALUE = Pattern.compile(VALUE_PATTERN);
    // 쉼표는 자릿수 구분("72,000")에만 쓴다. 뒤에 숫자 3자리가 오지 않는 쉼표는 "68,41"처럼 두 값을 이어 쓴 것이다.
    // 이 규칙은 서버에서만 본다. 스키마의 글자 모양(VALUE_PATTERN)은 LLM 서버가 처리할 수 있게 단순하게 둔다.
    private static final Pattern LIST_COMMA = Pattern.compile(",(?![0-9]{3}(?![0-9]))");

    // 문제에 남는 글은 한글, 키보드로 칠 수 있는 영문·숫자·기호, 표와 목록에 쓰는 몇 가지 기호만 쓰게 한다.
    // qwen4가 한자("明确指出", "方案的")를 섞어 써서 1회차 시험 10건 중 절반 넘게 버려졌다. LLM 서버는 이 모양 밖의 글자를 내지 못한다.
    // ■는 서버가 "■ 상황", "■ 자료 1." 머리글에만 쓴다. LLM이 쓰면 검사가 머리글과 LLM 글을 구분하지 못해 넣지 못하게 한다.
    private static final String LETTER = "[ -\\-/-~\\n\\t가-힣ㄱ-ㆎ·×÷±≥≤≠℃’‘“”–—□▲△▶▷○●◆◇★☆→←↑↓↔①-⑳─-╿]";
    private static final String SECTION_MARK = "■";
    // 서버가 붙이는 자료 머리글의 번호 부분 ("■ 자료 1.")
    private static final Pattern MATERIAL_NUMBER = Pattern.compile(SECTION_MARK + " 자료 [0-9]+\\.");
    // 서버가 붙이는 머리글 글자 ("■ 상황", "■ 자료 1."). 자료 제목은 LLM이 쓴 글이라 머리글에 넣지 않는다.
    private static final Pattern SECTION_HEADER = Pattern.compile(SECTION_MARK + " (?:상황|자료 [0-9]+\\.)");
    // "..."처럼 점을 세 번 이어 쓰지 못하게 한다. qwen4가 값을 "...(과제와 제출물)..."처럼 자리만 채워 내는 일이 많았다.
    private static final String TEXT_PATTERN = "^(" + LETTER + "|\\." + LETTER + "|\\.\\." + LETTER + ")*\\.{0,2}$";

    private final JsonMapper jsonMapper;

    /**
     * 문제 생성 답변의 모양을 돌려준다.
     *
     * @return LLM 서버에 넘길 JSON 스키마
     * */
    public Map<String, Object> schema() {
        Map<String, Object> clue = new LinkedHashMap<>();
        clue.put("quote", string(MIN_QUOTE_LENGTH, MAX_QUOTE_LENGTH));
        clue.put("meaning", string(MIN_SENTENCE_LENGTH, MAX_SENTENCE_LENGTH));

        Map<String, Object> material = new LinkedHashMap<>();
        material.put("title", string(MIN_TITLE_LENGTH, MAX_TITLE_LENGTH));
        material.put("content", string(MIN_REQUIREMENT_LENGTH, MAX_MATERIAL_LENGTH));

        Map<String, Object> findItem = new LinkedHashMap<>();
        findItem.put("item", string(MIN_SENTENCE_LENGTH, MAX_SENTENCE_LENGTH));
        findItem.put("expected_value", Map.of("type", "string", "pattern", VALUE_PATTERN));
        findItem.put("weight", weight());

        Map<String, Object> judgeItem = new LinkedHashMap<>();
        judgeItem.put("item", string(MIN_SENTENCE_LENGTH, MAX_SENTENCE_LENGTH));
        judgeItem.put("conditions", array(string(MIN_SENTENCE_LENGTH, MAX_SENTENCE_LENGTH), MIN_CONDITIONS, MAX_CONDITIONS));
        judgeItem.put("weight", weight());

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("plan", scratch(MIN_PLAN_LENGTH, MAX_PLAN_LENGTH));
        properties.put("title", string(MIN_TITLE_LENGTH, MAX_TITLE_LENGTH));
        // 상황(situation)은 배경과 자료 3~5개로 나눠 받고 코드가 "■ 상황", "■ 자료 1. 제목" 머리글을 붙여 합친다.
        // 한 칸으로 받으면 qwen4가 생각하던 글을 쏟아 넣거나 20자만 쓰고 끝냈다. 긴 글 칸에 큰 최소 길이와 글자 모양을 함께 걸면
        // LM Studio가 스키마를 처리하지 못해서("Unable to determine if regex is empty") 칸을 나눠 짧은 최소 길이를 건다.
        properties.put("background", string(MIN_REQUIREMENT_LENGTH, MAX_BACKGROUND_LENGTH));
        properties.put("materials", array(object(material), MIN_MATERIALS, MAX_MATERIALS));
        properties.put("requirement", string(MIN_REQUIREMENT_LENGTH, MAX_REQUIREMENT_LENGTH));
        properties.put("clues", array(object(clue), MIN_CLUES, MAX_CLUES));
        properties.put("formulas", array(Map.of("type", "string", "pattern", FORMULA_PATTERN), MIN_FORMULAS, MAX_FORMULAS));
        properties.put("estimated_minutes", Map.of("type", "integer"));
        properties.put("pass_score", Map.of("type", "integer"));
        properties.put("find_items", array(object(findItem), MIN_FIND_ITEMS, MAX_FIND_ITEMS));
        properties.put("judge_items", array(object(judgeItem), MIN_JUDGE_ITEMS, MAX_JUDGE_ITEMS));

        return object(properties);
    }

    /**
     * LLM 답변을 문제 초안으로 읽는다. FIND 항목을 앞에, JUDGE 항목을 뒤에 두어 평가 기준표 하나로 합친다.
     *
     * @param content LLM이 쓴 답변 글
     * @return 문제 초안. 값이 맞는지는 아직 확인하지 않은 상태다
     * @throws IllegalArgumentException 답변에서 JSON을 찾을 수 없거나 읽을 수 없을 때
     * */
    public PracticeProblemDraft parse(String content) {
        int start = content == null ? -1 : content.indexOf('{');
        int end = content == null ? -1 : content.lastIndexOf('}');

        if (start < 0 || end < start) {
            throw new IllegalArgumentException("문제 생성 답변에서 JSON을 찾을 수 없습니다.");
        }

        Answer answer;
        try {
            // 소수는 BigDecimal로 읽어 65.0000000000000001 같은 값이 double로 65.0이 되지 않게 한다.
            JsonNode tree = jsonMapper.reader().with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                    .readTree(content.substring(start, end + 1));
            rejectFractionalIntegers(tree);
            answer = jsonMapper.treeToValue(tree, Answer.class);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("문제 생성 답변을 JSON으로 읽을 수 없습니다.", e);
        }

        List<FindItem> findItems = answer.findItems() == null ? List.of() : answer.findItems();
        List<JudgeItem> judgeItems = answer.judgeItems() == null ? List.of() : answer.judgeItems();
        // 빈 항목이 섞여 있으면 아래에서 weight()를 부를 때 서버 오류가 난다. 답변 형식 오류로 돌려 다시 만들게 한다.
        // 목록이 아예 없으면 위에서 List.of()로 바뀌는데, List.of()는 contains(null)에서 NullPointerException을 던져서 stream으로 본다.
        if (findItems.stream().anyMatch(Objects::isNull) || judgeItems.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("find_items와 judge_items에 빈 항목(null)을 넣지 않습니다.");
        }
        rejectSectionMark(answer);
        rejectBlankMaterial(answer);

        List<Integer> weights = new ArrayList<>();
        findItems.forEach(find -> weights.add(find.weight()));
        judgeItems.forEach(judge -> weights.add(judge.weight()));
        List<Integer> scores = scoresOf(weights);

        List<PracticeCriteriaDraft> criteria = new ArrayList<>();
        for (FindItem find : findItems) {
            criteria.add(new PracticeCriteriaDraft(CriteriaType.FIND.name(), find.item(), find.expectedValue(),
                    List.of(), scores.get(criteria.size())));
        }
        for (JudgeItem judge : judgeItems) {
            criteria.add(new PracticeCriteriaDraft(CriteriaType.JUDGE.name(), judge.item(), "",
                    judge.conditions(), scores.get(criteria.size())));
        }

        return new PracticeProblemDraft(answer.title(), situationOf(answer), answer.requirement(), answer.clues(),
                answer.formulas(), answer.estimatedMinutes(), answer.passScore(), criteria);
    }

    // ■는 서버가 붙이는 머리글 표시다. LLM이 배경이나 자료에 ■를 쓰면 "■ 자료"를 기준으로 배경을 나누는 검사가 엉뚱한 곳에서
    // 끊겨, 그 뒤 배경 글이 정답 노출 검사를 건너뛴다. 스키마도 ■를 막지만 스키마를 지키지 않는 LLM 서버도 있어 여기서 한 번 더 본다.
    // 정수 칸(estimated_minutes, pass_score, weight)에 70.9 같은 소수가 오면 70으로 잘라 읽지 않고 다시 만들게 한다.
    // 65.0처럼 소수점 아래가 0이면 JSON에서 정수와 같은 값이라 그대로 65로 읽는다.
    private static void rejectFractionalIntegers(JsonNode tree) {
        List<JsonNode> integers = new ArrayList<>();
        integers.add(tree.path("estimated_minutes"));
        integers.add(tree.path("pass_score"));
        for (String items : List.of("find_items", "judge_items")) {
            for (JsonNode item : tree.path(items)) {
                integers.add(item.path("weight"));
            }
        }
        for (JsonNode number : integers) {
            if (number.isFloatingPointNumber() && number.decimalValue().stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException("estimated_minutes, pass_score, weight에는 소수가 아닌 정수를 씁니다: " + number);
            }
        }
    }

    private static void rejectSectionMark(Answer answer) {
        List<String> texts = new ArrayList<>();
        texts.add(answer.background());
        if (answer.materials() != null) {
            answer.materials().stream().filter(Objects::nonNull).forEach(material -> {
                texts.add(material.title());
                texts.add(material.content());
            });
        }
        if (answer.clues() != null) {
            answer.clues().stream().filter(Objects::nonNull).forEach(clue -> texts.add(clue.quote()));
        }
        if (texts.stream().anyMatch(text -> text != null && text.contains(SECTION_MARK))) {
            throw new IllegalArgumentException("background, materials, clues에는 " + SECTION_MARK
                    + "를 쓰지 않습니다. " + SECTION_MARK + " 머리글은 서버가 붙입니다.");
        }
    }

    // 제목이나 내용이 빈 자료에도 서버가 "■ 자료 N." 머리글을 붙이므로, 그대로 두면 형식 검증이 머리글만 있는 자료를 자료 1개로 센다.
    // 스키마는 최소 길이를 정하지만 공백만으로도 채울 수 있고, 스키마를 지키지 않는 LLM 서버도 있어 합치기 전에 본다.
    private static void rejectBlankMaterial(Answer answer) {
        if (answer.materials() == null) {
            return;
        }
        boolean blank = answer.materials().stream().anyMatch(material -> material == null
                || material.title() == null || material.title().isBlank()
                || material.content() == null || material.content().isBlank());
        if (blank) {
            throw new IllegalArgumentException("materials에 빈 자료가 있습니다. 자료마다 title과 content를 씁니다.");
        }
    }

    /**
     * FIND 정답 값이 숫자, 시각, 날짜, 버전 하나인지 본다. 스키마의 expected_value와 같은 모양인지 확인하고,
     * 쉼표로 두 값을 이어 쓴 값("68,41")도 거른다. 채점은 정답 글자 전체를 답안에서 찾으므로 값이 둘이면 맞는 답안도 0점이 된다.
     * 스키마를 지키지 않는 LLM 서버가 "사파리 38.2%" 같은 값을 내도 형식 검증에서 걸리게 한다.
     *
     * @param value FIND 정답 값
     * @return 값 하나면 true
     * */
    public static boolean isSingleValue(String value) {
        return value != null && SINGLE_VALUE.matcher(value).matches() && !LIST_COMMA.matcher(value).find();
    }

    /**
     * 상황 글에서 서버가 붙인 자료 번호("■ 자료 1.")를 뺀다. 정답이나 계산식의 숫자를 자료와 대조할 때 이 번호를 자료 숫자로 보면 안 된다.
     * LLM은 ■를 쓸 수 없으므로(rejectSectionMark) "■ 자료 숫자."는 언제나 서버가 붙인 머리글이다.
     *
     * @param situation 상황 글
     * @return 자료 번호를 뺀 상황 글
     * */
    public static String withoutMaterialNumbers(String situation) {
        return MATERIAL_NUMBER.matcher(Objects.toString(situation, "")).replaceAll(SECTION_MARK + " 자료");
    }

    /**
     * 상황 글에서 서버가 붙인 머리글 글자("상황", "자료 1.")를 뺀다. 단서 인용을 자료와 대조할 때 머리글을 LLM이 쓴 자료로 보면 안 된다.
     * ■는 남겨서 배경과 자료, 자료와 자료가 한 글로 이어지지 않게 한다. LLM은 ■를 쓸 수 없으므로 인용이 ■를 건너 맞는 일은 없다.
     *
     * @param situation 상황 글
     * @return 머리글 글자를 뺀 상황 글
     * */
    public static String withoutSectionHeaders(String situation) {
        return SECTION_HEADER.matcher(Objects.toString(situation, "")).replaceAll(SECTION_MARK);
    }

    // 배경과 자료를 지원자에게 보일 상황 글 하나로 합친다.
    private static String situationOf(Answer answer) {
        StringBuilder situation = new StringBuilder("■ 상황\n").append(Objects.toString(answer.background(), "").strip());
        List<Material> materials = answer.materials() == null ? List.of() : answer.materials();
        for (int i = 0; i < materials.size(); i++) {
            Material material = materials.get(i);
            if (material == null) {
                continue;
            }
            situation.append("\n\n■ 자료 ").append(i + 1).append(". ")
                    .append(Objects.toString(material.title(), "").strip()).append("\n")
                    .append(Objects.toString(material.content(), "").strip());
        }
        return situation.toString();
    }

    /**
     * 항목의 중요도를 합계 100점의 배점으로 바꾼다. 배점은 5점 단위이고, 모든 항목이 5점 이상 받는다.
     * 항목마다 5점을 먼저 주고, 남은 점수를 중요도에 비례해 나눈 뒤 반올림에서 남는 5점은 나머지가 큰 항목부터 준다.
     * 중요도가 없거나 1~5를 벗어나면 배점을 null로 두어 형식 검증에서 걸리게 한다.
     *
     * @param weights 항목 순서대로의 중요도
     * @return 항목 순서대로의 배점
     * */
    static List<Integer> scoresOf(List<Integer> weights) {
        int units = TOTAL_SCORE / SCORE_UNIT;
        boolean invalid = weights.isEmpty() || weights.size() > units
                || weights.stream().anyMatch(weight -> weight == null || !WEIGHTS.contains(weight));
        if (invalid) {
            return weights.stream().map(weight -> (Integer) null).toList();
        }

        int totalWeight = weights.stream().mapToInt(Integer::intValue).sum();
        int spareUnits = units - weights.size();

        // 나눗셈을 소수로 하면 같은 중요도인데 나머지가 0.6666666666666665와 0.666666666666667로 달라져 배점이 갈린다.
        // 그래서 몫과 나머지를 정수로 구한다. 나머지가 같으면 앞 항목부터 준다(sorted는 순서를 지킨다).
        int[] given = new int[weights.size()];
        int[] remainders = new int[weights.size()];
        int givenUnits = 0;
        for (int i = 0; i < weights.size(); i++) {
            int share = spareUnits * weights.get(i);
            given[i] = 1 + share / totalWeight;
            remainders[i] = share % totalWeight;
            givenUnits += given[i];
        }

        List<Integer> order = IntStream.range(0, weights.size()).boxed()
                .sorted((a, b) -> Integer.compare(remainders[b], remainders[a]))
                .toList();
        for (int i = 0; givenUnits < units; i++, givenUnits++) {
            given[order.get(i % order.size())]++;
        }

        return IntStream.of(given).map(unit -> unit * SCORE_UNIT).boxed().toList();
    }

    // 문제에 저장되는 글 칸. 쓸 수 있는 글자를 정해 둔다.
    private Map<String, Object> string(int minLength, int maxLength) {
        return Map.of("type", "string", "minLength", minLength, "maxLength", maxLength, "pattern", TEXT_PATTERN);
    }

    // 저장하지 않는 생각할 자리. 글자를 막지 않는다.
    private Map<String, Object> scratch(int minLength, int maxLength) {
        return Map.of("type", "string", "minLength", minLength, "maxLength", maxLength);
    }

    private Map<String, Object> weight() {
        return Map.of("type", "integer", "enum", WEIGHTS);
    }

    private Map<String, Object> array(Map<String, Object> items, int minItems, int maxItems) {
        return Map.of("type", "array", "items", items, "minItems", minItems, "maxItems", maxItems);
    }

    // 적힌 순서대로 모든 값을 반드시 내고, 적히지 않은 값은 내지 못하게 한다.
    private Map<String, Object> object(Map<String, Object> properties) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.copyOf(properties.keySet()));
        schema.put("additionalProperties", false);

        return schema;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Answer(
            String title,
            String background,
            List<Material> materials,
            String requirement,
            List<PracticeClueDraft> clues,
            List<String> formulas,
            @JsonProperty("estimated_minutes") Integer estimatedMinutes,
            @JsonProperty("pass_score") Integer passScore,
            @JsonProperty("find_items") List<FindItem> findItems,
            @JsonProperty("judge_items") List<JudgeItem> judgeItems
    ) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Material(String title, String content) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record FindItem(String item, @JsonProperty("expected_value") String expectedValue, Integer weight) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record JudgeItem(String item, List<String> conditions, Integer weight) { }
}
