package com.slop.orot.domain.practice.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PracticeConditionTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("문장만 저장된 조건과 이유까지 저장된 조건을 모두 읽는다")
    void readsBothFormats() {
        List<PracticeCondition> conditions = jsonMapper.readValue(
                "[\"원인을 말한다\", {\"text\": \"해결 방법을 제안한다\", \"reason\": \"같은 문제를 막으려면 필요해요.\"}]",
                new TypeReference<>() { });

        assertThat(conditions).containsExactly(
                new PracticeCondition("원인을 말한다", null),
                new PracticeCondition("해결 방법을 제안한다", "같은 문제를 막으려면 필요해요."));
        assertThat(jsonMapper.readValue(jsonMapper.writeValueAsString(conditions),
                new TypeReference<List<PracticeCondition>>() { })).isEqualTo(conditions);
    }
}
