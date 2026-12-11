package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PracticeGenerationResponseFormatTest {

    private final PracticeGenerationResponseFormat format = new PracticeGenerationResponseFormat(JsonMapper.builder().build());

    @Test
    @DisplayName("스키마는 모든 값을 필수로 하고 다른 값을 막는다")
    @SuppressWarnings("unchecked")
    void schema() {
        Map<String, Object> schema = format.schema();

        assertThat((List<String>) schema.get("required")).containsExactly("plan", "title", "background", "materials", "requirement",
                "clues", "formulas", "estimated_minutes", "pass_score", "find_items", "judge_items");
        assertThat(schema.get("additionalProperties")).isEqualTo(false);
    }

    @Test
    @DisplayName("앞뒤에 다른 글이 붙어도 JSON을 초안으로 읽는다")
    void parse() {
        String answer = """
                생각 끝.
                {"title":"제목","background":"배경","materials":[{"title":"서버 로그","content":"로그 내용"},{"title":"메일","content":"메일 내용"}],"requirement":"요구",
                 "clues":[{"quote":"인용","meaning":"의미"}],
                 "formulas":["1 + 1 = 2"],
                 "estimated_minutes":60,"pass_score":65,
                 "find_items":[{"item":"찾기 항목","expected_value":"72,000","weight":2}],
                 "judge_items":[{"item":"판단 항목","conditions":["조건 1","조건 2"],"weight":5}]}
                """;

        PracticeProblemDraft draft = format.parse(answer);

        assertThat(draft.title()).isEqualTo("제목");
        assertThat(draft.clues().get(0).quote()).isEqualTo("인용");
        assertThat(draft.estimatedMinutes()).isEqualTo(60);
        assertThat(draft.situation()).isEqualTo("■ 상황\n배경\n\n■ 자료 1. 서버 로그\n로그 내용\n\n■ 자료 2. 메일\n메일 내용");
        assertThat(draft.criteria()).hasSize(2);
        assertThat(draft.criteria().get(0).itemType()).isEqualTo("FIND");
        assertThat(draft.criteria().get(0).expectedValue()).isEqualTo("72,000");
        assertThat(draft.criteria().get(0).conditions()).isEmpty();
        assertThat(draft.criteria().get(0).maxScore()).isEqualTo(30);
        assertThat(draft.criteria().get(1).maxScore()).isEqualTo(70);
        assertThat(draft.criteria().get(1).itemType()).isEqualTo("JUDGE");
        assertThat(draft.criteria().get(1).expectedValue()).isEmpty();
        assertThat(draft.criteria().get(1).conditions()).containsExactly("조건 1", "조건 2");
    }

    @Test
    @DisplayName("JSON이 없거나 깨지면 IllegalArgumentException")
    void parse_invalid() {
        assertThatThrownBy(() -> format.parse("답이 없습니다")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> format.parse("{\"title\": }")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("정수 칸에 소수가 오면 잘라 읽지 않고 IllegalArgumentException")
    void parse_decimalInIntegerField() {
        String answer = """
                {"title":"제목","background":"배경","materials":[{"title":"서버 로그","content":"로그 내용"},{"title":"메일","content":"메일 내용"}],"requirement":"요구",
                 "clues":[{"quote":"인용","meaning":"의미"}],
                 "formulas":["1 + 1 = 2"],
                 "estimated_minutes":60,"pass_score":65,
                 "find_items":[{"item":"찾기 항목","expected_value":"72,000","weight":2}],
                 "judge_items":[{"item":"판단 항목","conditions":["조건 1","조건 2"],"weight":5}]}
                """;

        assertThat(format.parse(answer).passScore()).isEqualTo(65);
        assertThat(format.parse(answer.replace("\"pass_score\":65", "\"pass_score\":65.0")).passScore()).isEqualTo(65);
        assertThat(format.parse(answer.replace("\"pass_score\":65", "\"pass_score\":6.5e1")).passScore()).isEqualTo(65);
        assertThat(format.parse(answer.replace("\"weight\":2", "\"weight\":2.00")).criteria()).isEqualTo(format.parse(answer).criteria());
        assertThatThrownBy(() -> format.parse(answer.replace("\"pass_score\":65", "\"pass_score\":65.0000000000000001")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> format.parse(answer.replace("\"estimated_minutes\":60", "\"estimated_minutes\":59.5")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> format.parse(answer.replace("\"pass_score\":65", "\"pass_score\":1e10")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> format.parse(answer.replace("\"weight\":5", "\"weight\":true")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> format.parse(answer.replace("\"pass_score\":65", "\"pass_score\":70.9")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> format.parse(answer.replace("\"weight\":2", "\"weight\":2.5")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("빈 평가 항목이나 서버 머리글 표시(■)가 든 답변은 IllegalArgumentException")
    void parse_nullItemOrSectionMark() {
        String nullItem = """
                {"title":"제목","background":"배경","materials":[{"title":"서버 로그","content":"로그 내용"}],"requirement":"요구",
                 "clues":[{"quote":"인용","meaning":"의미"}],"formulas":["1 + 1 = 2"],"estimated_minutes":60,"pass_score":65,
                 "find_items":[null],"judge_items":[{"item":"판단 항목","conditions":["조건 1","조건 2"],"weight":5}]}
                """;
        String markInBackground = """
                {"title":"제목","background":"배경 ■ 자료 9. 숨긴 글 72,000","materials":[{"title":"서버 로그","content":"로그 내용"}],
                 "requirement":"요구","clues":[{"quote":"인용","meaning":"의미"}],"formulas":["1 + 1 = 2"],
                 "estimated_minutes":60,"pass_score":65,
                 "find_items":[{"item":"찾기 항목","expected_value":"72,000","weight":2}],
                 "judge_items":[{"item":"판단 항목","conditions":["조건 1","조건 2"],"weight":5}]}
                """;

        assertThatThrownBy(() -> format.parse(nullItem)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> format.parse(markInBackground)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("■");
    }

    @Test
    @DisplayName("제목이나 내용이 빈 자료가 든 답변은 IllegalArgumentException")
    void parse_blankMaterial() {
        String rest = """
                "requirement":"요구","clues":[{"quote":"인용","meaning":"의미"}],"formulas":["1 + 1 = 2"],
                 "estimated_minutes":60,"pass_score":65,
                 "find_items":[{"item":"찾기 항목","expected_value":"72,000","weight":2}],
                 "judge_items":[{"item":"판단 항목","conditions":["조건 1","조건 2"],"weight":5}]}
                """;
        String head = "{\"title\":\"제목\",\"background\":\"배경\",\"materials\":[{\"title\":\"서버 로그\",\"content\":\"로그 내용\"},";

        List<String> blankMaterials = List.of(
                "{\"title\":\"\",\"content\":\"\"}",
                "{\"title\":\"빈 자료\",\"content\":\"          \"}",
                "{\"title\":\" \",\"content\":\"로그 내용\"}",
                "{\"title\":\"내용 없는 자료\"}",
                "null");

        assertThat(blankMaterials).allSatisfy(material ->
                assertThatThrownBy(() -> format.parse(head + material + "]," + rest))
                        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("빈 자료"));
        assertThat(format.parse(head + "{\"title\":\"배포 기록\",\"content\":\"배포 내용\"}]," + rest).situation())
                .contains("■ 자료 2. 배포 기록");
    }

    @Test
    @DisplayName("평가 항목 목록이 빠진 답변은 서버 오류 없이 읽고, 형식 검증에서 걸린다")
    void parse_missingItemLists() {
        String nullFindItems = """
                {"title":"제목","background":"배경","materials":[{"title":"서버 로그","content":"로그 내용"}],"requirement":"요구",
                 "clues":[{"quote":"인용","meaning":"의미"}],"formulas":["1 + 1 = 2"],"estimated_minutes":60,"pass_score":65,
                 "find_items":null,"judge_items":[{"item":"판단 항목","conditions":["조건 1","조건 2"],"weight":5}]}
                """;

        PracticeProblemDraft empty = format.parse("{}");
        PracticeProblemDraft withoutFind = format.parse(nullFindItems);

        assertThat(empty.criteria()).isEmpty();
        assertThat(withoutFind.criteria()).extracting("itemType").containsExactly("JUDGE");
        PracticeProblemDraftValidator validator = new PracticeProblemDraftValidator();
        assertThat(validator.validate(empty)).anyMatch(problem -> problem.contains("criteria"));
        assertThat(validator.validate(withoutFind)).anyMatch(problem -> problem.contains("지금은 FIND 0개, JUDGE 1개"));
    }

    @Test
    @DisplayName("FIND 정답 값이 값 하나인지 스키마와 같은 모양으로 확인한다")
    void isSingleValue() {
        assertThat(List.of("72,000", "1,234,567.5", "14:02:05", "2024-03-11 14:20", "38.2%", "-15", "1.2.3"))
                .allMatch(PracticeGenerationResponseFormat::isSingleValue);
        assertThat(List.of("30초", "사파리 38.2%", "17965, 22480, 9612", "운영팀", ""))
                .noneMatch(PracticeGenerationResponseFormat::isSingleValue);
        // 쉼표 뒤에 숫자 3자리가 오지 않으면 자릿수 구분이 아니라 두 값을 이어 쓴 것이다.
        assertThat(List.of("68,41", "1,2,3", "12,34", "72,0000"))
                .noneMatch(PracticeGenerationResponseFormat::isSingleValue);
        assertThat(PracticeGenerationResponseFormat.isSingleValue(null)).isFalse();
    }

    @Test
    @DisplayName("같은 중요도의 항목은 같은 배점을 받는다")
    void scoresOf_sameWeightSameScore() {
        assertThat(PracticeGenerationResponseFormat.scoresOf(java.util.List.of(2, 2, 3, 5))).containsExactly(20, 20, 25, 35);
    }

    @Test
    @DisplayName("중요도를 5점 단위 배점으로 나누면 합계가 100이다")
    void scoresOf_sumsTo100() {
        assertThat(PracticeGenerationResponseFormat.scoresOf(java.util.List.of(3, 3, 3))).containsExactly(35, 35, 30);
        assertThat(PracticeGenerationResponseFormat.scoresOf(java.util.List.of(1, 5, 5, 4, 2)))
                .allMatch(score -> score % 5 == 0 && score >= 5)
                .satisfies(scores -> assertThat(scores.stream().mapToInt(Integer::intValue).sum()).isEqualTo(100));
    }

    @Test
    @DisplayName("중요도가 범위를 벗어나면 배점을 비워 둔다")
    void scoresOf_invalidWeight() {
        assertThat(PracticeGenerationResponseFormat.scoresOf(java.util.Arrays.asList(3, null))).containsOnlyNulls();
        assertThat(PracticeGenerationResponseFormat.scoresOf(java.util.List.of(3, 9))).containsOnlyNulls();
    }

    @Test
    @DisplayName("문제 글 칸은 한글과 영문 기호만 받고, 한자와 \"...\"는 받지 않는다")
    @SuppressWarnings("unchecked")
    void schema_textPattern() {
        Map<String, Object> properties = (Map<String, Object>) format.schema().get("properties");
        Pattern pattern = Pattern.compile((String) ((Map<String, Object>) properties.get("requirement")).get("pattern"));
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();

        assertThat(pattern.matcher(valid.situation().replace("■", "")).matches()).isTrue();
        assertThat(pattern.matcher(valid.requirement()).matches()).isTrue();
        assertThat(pattern.matcher("□ 로그 (v1.2, ../config) → 72,000원").matches()).isTrue();
        // ■는 서버 머리글에만 쓴다
        assertThat(pattern.matcher("■ 자료 9. 숨긴 글").matches()).isFalse();
        assertThat(pattern.matcher("서로 다름을明确指出한다").matches()).isFalse();
        assertThat(pattern.matcher("과제: ... 제출물").matches()).isFalse();
        assertThat(pattern.matcher("과제…").matches()).isFalse();
        assertThat(((Map<String, Object>) properties.get("plan")).get("pattern")).isNull();
    }

    @Test
    @DisplayName("계산식은 오른쪽이 숫자 한 자리여도 받고, 설명 글이나 관계를 이어 쓴 식은 받지 않는다")
    @SuppressWarnings("unchecked")
    void schema_formulaPattern() {
        Map<String, Object> properties = (Map<String, Object>) format.schema().get("properties");
        Map<String, Object> formulas = (Map<String, Object>) properties.get("formulas");
        Pattern pattern = Pattern.compile((String) ((Map<String, Object>) formulas.get("items")).get("pattern"));

        assertThat(List.of("1 + 1 = 2", "84 > 4", "1 + 9 = 10", "84 > 40", "(200 + 150) * 2 = 700", "38.2% > 30%"))
                .allMatch(formula -> pattern.matcher(formula).matches());
        assertThat(List.of("84 > ", "84 > (", "a = b", "1 = 1 < 2", "정산금 = 72000"))
                .noneMatch(formula -> pattern.matcher(formula).matches());
    }

    @Test
    @DisplayName("FIND 정답 값은 숫자, 시각, 날짜 하나만 받는다")
    @SuppressWarnings("unchecked")
    void schema_valuePattern() {
        Map<String, Object> properties = (Map<String, Object>) format.schema().get("properties");
        Map<String, Object> findItems = (Map<String, Object>) properties.get("find_items");
        Map<String, Object> item = (Map<String, Object>) ((Map<String, Object>) findItems.get("items")).get("properties");
        Pattern pattern = Pattern.compile((String) ((Map<String, Object>) item.get("expected_value")).get("pattern"));

        assertThat(List.of("72,000", "14:02:05", "2024-03-11 14:20", "38.2%", "-15", "1.2.3"))
                .allMatch(value -> pattern.matcher(value).matches());
        assertThat(List.of("30초", "사파리 38.2%", "17965, 22480, 9612", "12,480 - 12,360 = 120", "read:order", "68, 41", "8, 1"))
                .noneMatch(value -> pattern.matcher(value).matches());
    }
}
