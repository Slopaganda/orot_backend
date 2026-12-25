package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeGradingResult;
import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.ConditionCheck;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PracticeGradingResponseFormatTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final PracticeGradingResponseFormat practiceGradingResponseFormat =
            new PracticeGradingResponseFormat(jsonMapper);

    @Test
    @DisplayName("스키마는 따져 보는 칸, 평가 항목, 총평을 이 순서로 모두 내게 하고 다른 값은 막는다")
    @SuppressWarnings("unchecked")
    void schema_requiresAnalysisItemsAndSummaryInOrder() {
        Map<String, Object> schema = practiceGradingResponseFormat.schema(List.of(findCriteria(), judgeCriteria()), "3020ms다.", "3020ms다.");

        assertThat(schema.get("type")).isEqualTo("object");
        assertThat(schema.get("additionalProperties")).isEqualTo(false);
        assertThat((List<String>) schema.get("required")).containsExactly("analysis", "item_1", "item_2", "summary");
        assertThat(((Map<String, Object>) schema.get("properties")).keySet())
                .containsExactly("analysis", "item_1", "item_2", "summary");
    }

    @Test
    @DisplayName("FIND 항목은 met과 reason을, JUDGE 항목은 조건 수만큼의 check와 reason을 내게 한다")
    @SuppressWarnings("unchecked")
    void schema_itemsFollowCriteriaType() {
        Map<String, Object> properties = (Map<String, Object>) practiceGradingResponseFormat
                .schema(List.of(findCriteria(), judgeCriteria()), "3020ms다.", "3020ms다.").get("properties");

        Map<String, Object> find = (Map<String, Object>) properties.get("item_1");
        assertThat((List<String>) find.get("required")).containsExactly("met", "reason");
        assertThat(find.get("additionalProperties")).isEqualTo(false);

        Map<String, Object> judge = (Map<String, Object>) properties.get("item_2");
        assertThat((List<String>) judge.get("required")).containsExactly("check_1", "check_2", "reason");

        Map<String, Object> check = (Map<String, Object>) ((Map<String, Object>) judge.get("properties")).get("check_1");
        for (Map<String, Object> choice : (List<Map<String, Object>>) check.get("anyOf")) {
            assertThat((List<String>) choice.get("required")).containsExactly("met", "evidence");
            assertThat(choice.get("additionalProperties")).isEqualTo(false);
        }
    }

    @Test
    @DisplayName("충족이면 근거를 하나 이상 고르게 하고, 충족이 아니면 근거를 비울 수 있다")
    void schema_metCheckNeedsEvidence() {
        List<Map<String, Object>> choices = checkChoices("3020ms다.");

        assertThat(choices).hasSize(2);
        assertThat(choices.get(0).get("met")).isEqualTo(Map.of("type", "boolean", "enum", List.of(true)));
        assertThat(choices.get(0).get("evidence")).isEqualTo(Map.of("type", "array", "minItems", 1, "maxItems", 3,
                "items", Map.of("type", "string", "enum", List.of("3020ms다."))));
        assertThat(choices.get(1).get("met")).isEqualTo(Map.of("type", "boolean", "enum", List.of(false)));
        assertThat(choices.get(1).get("evidence")).isEqualTo(Map.of("type", "array", "minItems", 0, "maxItems", 3,
                "items", Map.of("type", "string", "enum", List.of("3020ms다."))));
    }

    @Test
    @DisplayName("근거는 답안의 문장 중에서만 고르고, 마침표 없이 긴 글은 200자 안에서 나눈다")
    void schema_evidenceChoosesFromAnswerSentences() {
        assertThat(evidenceChoices("원인은 17.5초예요. 고쳐요!\n\n고쳐요!\n  a.b를 바꿔요"))
                .containsExactly("원인은 17.5초예요.", "고쳐요!", "a.b를 바꿔요");

        String longText = "가나다 ".repeat(150).strip() + "라".repeat(450);
        List<String> pieces = evidenceChoices(longText);
        assertThat(pieces).allSatisfy(piece -> {
            assertThat(piece.length()).isLessThanOrEqualTo(200);
            assertThat(PracticeTextMatcher.containsQuote(piece, longText)).isTrue();
        });
        assertThat(pieces).contains("라".repeat(200));
    }

    @Test
    @DisplayName("줄 맨 앞의 번호는 떼어 내지 않고 뒤 문장과 함께 고르게 한다")
    void schema_evidenceKeepsListNumberWithSentence() {
        assertThat(evidenceChoices("1. 규모\n한도를 넘은 환불은 14건입니다. 두 번 환불은 9건입니다.\n 12. 서버가 검사합니다. 넘으면 거절합니다."))
                .containsExactly("1. 규모", "한도를 넘은 환불은 14건입니다.", "두 번 환불은 9건입니다.",
                        "12. 서버가 검사합니다.", "넘으면 거절합니다.");
        assertThat(evidenceChoices("답은 5. 그래서 고쳐요.")).containsExactly("답은 5.", "그래서 고쳐요.");
    }

    @SuppressWarnings("unchecked")
    private List<String> evidenceChoices(String answer) {
        Map<String, Object> evidence = (Map<String, Object>) checkChoices(answer).get(0).get("evidence");

        return (List<String>) ((Map<String, Object>) evidence.get("items")).get("enum");
    }

    // 조건 하나의 결과로 낼 수 있는 모양(충족, 충족 아님)의 속성을 차례로 꺼낸다
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> checkChoices(String answer) {
        Map<String, Object> schema = practiceGradingResponseFormat.schema(List.of(judgeCriteria()), answer, answer);
        for (String name : List.of("properties", "item_2", "properties", "check_1")) {
            schema = (Map<String, Object>) schema.get(name);
        }

        return ((List<Map<String, Object>>) schema.get("anyOf")).stream()
                .map(choice -> (Map<String, Object>) choice.get("properties"))
                .toList();
    }

    @Test
    @DisplayName("따져 보는 칸은 줄임표로 비우지 못하고, 모든 글에는 길이 한도가 있다")
    @SuppressWarnings("unchecked")
    void schema_analysisIsNotPlaceholderAndTextsAreLimited() {
        Map<String, Object> properties = (Map<String, Object>) practiceGradingResponseFormat
                .schema(List.of(findCriteria()), "3020ms다.", "3020ms다.").get("properties");
        Map<String, Object> analysis = (Map<String, Object>) properties.get("analysis");
        Pattern pattern = Pattern.compile((String) analysis.get("pattern"));

        assertThat(analysis.get("maxLength")).isEqualTo(1000);
        assertThat(summaryPattern("3020ms다.").matcher("값을 ".repeat(90) + "적었어요.").matches()).isTrue();
        assertThat(summaryPattern("3020ms다.").matcher("값을 ".repeat(91) + "적었어요.").matches()).isFalse();
        assertThat(pattern.matcher("...").matches()).isFalse();
        assertThat(pattern.matcher("…").matches()).isFalse();
        assertThat(pattern.matcher("조건 1: 3020ms를 적음.\n조건 2: 없음").matches()).isTrue();
    }

    @Test
    @DisplayName("판정 이유와 총평은 줄임표나 짧은 글, JSON을 깨뜨리는 글자를 받지 않는다")
    @SuppressWarnings("unchecked")
    void schema_textPatternRejectsPlaceholders() {
        Map<String, Object> properties = (Map<String, Object>) practiceGradingResponseFormat
                .schema(List.of(findCriteria()), "3020ms다.",
                        "3020 ms. application.yml의 timezone은 Asia/Seoul이고 user-id로 찾는다. if (orderAmount > 40000)").get("properties");
        Map<String, Object> summary = (Map<String, Object>) properties.get("summary");
        Map<String, Object> reason = (Map<String, Object>)
                ((Map<String, Object>) ((Map<String, Object>) properties.get("item_1")).get("properties")).get("reason");
        Pattern pattern = Pattern.compile((String) summary.get("pattern"));

        assertThat(reason).isEqualTo(summary);
        assertThat(pattern.matcher("가장 느린 구간을 정확히 찾았어요.").matches()).isTrue();
        assertThat(pattern.matcher("'3020 ms'라고 답안에 적었어요.").matches()).isTrue();
        assertThat(pattern.matcher("...").matches()).isFalse();
        assertThat(pattern.matcher("... 나중에 채울게요.").matches()).isFalse();
        assertThat(pattern.matcher("좋아요.").matches()).isFalse();
        assertThat(pattern.matcher("답안에 \"3020\"이라고 적었어요.").matches()).isFalse();
        assertThat(pattern.matcher("첫 줄이에요.\n둘째 줄이에요.").matches()).isFalse();
        assertThat(pattern.matcher("답안이 원인을 다指는다고 적었어요.").matches()).isFalse();
        assertThat(pattern.matcher("답안에는 결과만 있고").matches()).isFalse();
        assertThat(pattern.matcher("답안에는 ... 만 적혀 있어요.").matches()).isFalse();
        assertThat(pattern.matcher("발송된 사실을-policy 위반으로 짚었어요.").matches()).isFalse();
        assertThat(pattern.matcher("발송 시각과 영향Received 건수를 적었어요.").matches()).isFalse();
        assertThat(pattern.matcher("발송 시각을pecific히 적지 않았어요.").matches()).isFalse();
        assertThat(pattern.matcher("timezone을 Asia/Seoul로 바꾸고, 2026-06-15에 (B-22871) 확인했어요. 값은 17.5예요.").matches()).isTrue();
        assertThat(pattern.matcher("코드를 `orderAmount >= 40000`으로 바꿨어요. '이상'과 user-id를 설명했습니다.").matches()).isTrue();
        assertThat(pattern.matcher("약9시간 차이를 application.yml에서 찾았어요.").matches()).isTrue();
    }

    @Test
    @DisplayName("판정 이유와 총평의 영어 낱말은 LLM이 받은 글에 있는 것과 대문자 말, 숫자에 붙은 단위만 쓰게 한다")
    void schema_textPatternAllowsOnlyGivenEnglishWords() {
        Pattern pattern = summaryPattern("Redis에 담은 refund_status를 cron으로 지운다.");

        for (String text : List.of("Redis에 담은 값을 cron이 지운다고 적었어요.", "`SELECT refund_status`로 확인했어요.",
                "UTC와 한국 시각의 차이를 적었어요.", "60kg과 300ms, 1.5배를 비교했어요.", "처리량이 -3% 줄었다고 적었어요.")) {
            assertThat(pattern.matcher(text).matches()).as(text).isTrue();
        }
        for (String text : List.of("큰 AI로 보내는 방식을 adopted하고 금액을 적었어요.", "Additionally 손님이 할 일을 적었어요.",
                "다른 물건으로 Seen다고 적었어요.", "근거로.compare하지 않았어요.", "평균을 simply 나눈 값이에요.", "Redisson을 적었어요.")) {
            assertThat(pattern.matcher(text).matches()).as(text).isFalse();
        }
    }

    @Test
    @DisplayName("LLM이 받은 글에 영어 낱말이 없어도 줄임표는 받지 않고, 너무 많으면 영어 낱말을 막지 않는다")
    void schema_textPatternWithoutOrTooManyEnglishWords() {
        Pattern withoutWord = summaryPattern("주문 3건을 확인한다.");
        assertThat(withoutWord.matcher("주문 3건을 모두 확인했어요.").matches()).isTrue();
        assertThat(withoutWord.matcher("답안에는 ... 만 적혀 있어요.").matches()).isFalse();
        assertThat(withoutWord.matcher("방식을 adopted하고 적었어요.").matches()).isFalse();

        String words = IntStream.range(0, 300).mapToObj(i -> "word" + i).collect(Collectors.joining(" "));
        assertThat(summaryPattern(words).matcher("방식을 adopted하고 적었어요.").matches()).isFalse();

        Pattern tooManyWords = summaryPattern(words + " one-more");
        assertThat(tooManyWords.matcher("방식을 adopted하고 적었어요.").matches()).isTrue();
        assertThat(tooManyWords.matcher("답안에는 ... 만 적혀 있어요.").matches()).isFalse();
    }

    // LLM에 보낼 입력이 userPrompt일 때 총평이 지켜야 하는 모양을 꺼낸다
    @SuppressWarnings("unchecked")
    private Pattern summaryPattern(String userPrompt) {
        Map<String, Object> properties = (Map<String, Object>) practiceGradingResponseFormat
                .schema(List.of(findCriteria()), "3020ms다.", userPrompt).get("properties");

        return Pattern.compile((String) ((Map<String, Object>) properties.get("summary")).get("pattern"));
    }

    @Test
    @DisplayName("판정 이유나 총평이 줄임표로 끊기거나 채점 용어가 섞였으면 읽지 않는다")
    void parse_brokenText_throws() {
        for (String text : List.of("답안에는 ... 만 있어요.", "met: true? Hmm. The rule: 맞아요.",
                "check_1은 충족이에요.", "잘한 점과 놓친 점을 함께 담고, 과장하지 않습니다.", "답안 전체에 대한 총평을 ~체로 3문장 이내로 써요.")) {
            assertThatThrownBy(() -> practiceGradingResponseFormat.parse(
                    "{\"item_1\":{\"met\":true,\"reason\":\"" + text + "\"},\"summary\":\"총평\"}"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> practiceGradingResponseFormat.parse(
                    "{\"item_1\":{\"met\":true,\"reason\":\"근거\"},\"summary\":\"" + text + "\"}"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    @DisplayName("답안에 정답 값이 없는 FIND 항목은 met을 false로, reason을 정해진 문장으로만 내게 한다")
    @SuppressWarnings("unchecked")
    void schema_valueNotInAnswer_isFixed() {
        Map<String, Object> properties = (Map<String, Object>) practiceGradingResponseFormat
                .schema(List.of(findCriteria()), "302ms다.", "302ms다.").get("properties");
        Map<String, Object> find = (Map<String, Object>) ((Map<String, Object>) properties.get("item_1")).get("properties");

        assertThat(find.get("met")).isEqualTo(Map.of("type", "boolean", "enum", List.of(false)));
        assertThat(find.get("reason")).isEqualTo(
                Map.of("type", "string", "enum", List.of(PracticeScoreCalculator.VALUE_NOT_FOUND_REASON)));
    }

    @Test
    @DisplayName("스키마는 JSON으로 바꿔 보낼 수 있다")
    void schema_serializesToJson() {
        String json = jsonMapper.writeValueAsString(
                practiceGradingResponseFormat.schema(List.of(findCriteria(), judgeCriteria()), "3020ms다.", "3020ms다."));

        assertThat(json).startsWith("{\"type\":\"object\",\"properties\":{\"analysis\":{");
        assertThat(json).contains("\"maxLength\":1000", "\"item_1\":");
    }

    @Test
    @DisplayName("FIND 항목은 met을, JUDGE 항목은 조건별 결과를 읽고 총평을 함께 돌려준다")
    void parse_readsItemsAndSummary() {
        PracticeGradingResult result = practiceGradingResponseFormat.parse("""
                {"analysis":"조건 1은 충족, 조건 2는 언급 없음.",
                 "item_1":{"met":true,"reason":"지연 구간을 찾았어요."},
                 "item_2":{"check_1":{"met":true,"evidence":["원인은 인덱스가 없어서다."]},
                           "check_2":{"met":false,"evidence":[]},
                           "reason":"원인만 적었어요."},
                 "summary":"원인은 잘 찾았어요."}
                """);

        assertThat(result.summary()).isEqualTo("원인은 잘 찾았어요.");
        assertThat(result.practiceJudgments()).containsExactly(
                new PracticeJudgment(1L, true, null, "지연 구간을 찾았어요."),
                new PracticeJudgment(2L, false, List.of(
                        new ConditionCheck(1, true, List.of("원인은 인덱스가 없어서다.")),
                        new ConditionCheck(2, false, List.of())), "원인만 적었어요."));
    }

    @Test
    @DisplayName("JSON 앞뒤에 다른 글이 붙어 있어도 읽고, 빠진 인용은 빈 목록으로 읽는다")
    void parse_ignoresTextAroundJsonAndFillsMissingEvidence() {
        PracticeGradingResult result = practiceGradingResponseFormat.parse("""
                채점 결과입니다.
                ```json
                {"item_2":{"check_1":{"met":false},"reason":"부족해요."},"summary":"다시 살펴봐요."}
                ```
                """);

        assertThat(result.practiceJudgments()).containsExactly(
                new PracticeJudgment(2L, false, List.of(new ConditionCheck(1, false, List.of())), "부족해요."));
        assertThat(result.summary()).isEqualTo("다시 살펴봐요.");
    }

    @Test
    @DisplayName("총평이 없으면 총평을 비워 돌려준다")
    void parse_missingSummary_returnsNullSummary() {
        PracticeGradingResult result = practiceGradingResponseFormat.parse(
                "{\"item_1\":{\"met\":true,\"reason\":\"찾았어요.\"}}");

        assertThat(result.summary()).isNull();
    }

    @Test
    @DisplayName("JSON이 아니면 읽지 않는다")
    void parse_notJson_throws() {
        assertThatThrownBy(() -> practiceGradingResponseFormat.parse("이 답안은 채점할 수 없습니다."))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceGradingResponseFormat.parse("{\"item_1\":{\"met\":true,"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceGradingResponseFormat.parse(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("충족 여부(met)가 없거나 true, false가 아니면 불충족으로 읽지 않고 거절한다")
    void parse_missingMet_throws() {
        assertThatThrownBy(() -> practiceGradingResponseFormat.parse(
                "{\"item_1\":{\"reason\":\"정답을 정확하게 작성했어요.\"},\"summary\":\"총평\"}"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceGradingResponseFormat.parse(
                "{\"item_1\":{\"met\":\"true\",\"reason\":\"근거\"},\"summary\":\"총평\"}"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceGradingResponseFormat.parse(
                "{\"item_2\":{\"check_1\":{\"evidence\":[\"인용\"]},\"reason\":\"근거\"},\"summary\":\"총평\"}"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("항목별 판정이 없거나 항목 ID, 조건 번호를 읽을 수 없으면 읽지 않는다")
    void parse_missingRequiredValues_throws() {
        assertThatThrownBy(() -> practiceGradingResponseFormat.parse("{\"summary\":\"총평\"}"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceGradingResponseFormat.parse(
                "{\"item_x\":{\"met\":true,\"reason\":\"근거\"},\"summary\":\"총평\"}"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceGradingResponseFormat.parse(
                "{\"item_2\":{\"check_a\":{\"met\":true,\"evidence\":[]},\"reason\":\"근거\"},\"summary\":\"총평\"}"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static PracticeCriteria findCriteria() {
        PracticeCriteria criteria = PracticeCriteria.builder()
                .itemType(CriteriaType.FIND)
                .item("가장 큰 지연 구간의 시간을 찾았는가")
                .expectedValue("3020")
                .maxScore(40)
                .build();
        ReflectionTestUtils.setField(criteria, "practiceCriteriaId", 1L);

        return criteria;
    }

    private static PracticeCriteria judgeCriteria() {
        PracticeCriteria criteria = PracticeCriteria.builder()
                .itemType(CriteriaType.JUDGE)
                .item("원인과 해결 방법을 설명했는가")
                .conditions(List.of("원인을 말한다", "해결 방법을 제안한다"))
                .maxScore(60)
                .build();
        ReflectionTestUtils.setField(criteria, "practiceCriteriaId", 2L);

        return criteria;
    }
}
