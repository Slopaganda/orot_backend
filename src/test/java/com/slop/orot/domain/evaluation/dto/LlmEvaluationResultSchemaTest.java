package com.slop.orot.domain.evaluation.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.converter.BeanOutputConverter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class LlmEvaluationResultSchemaTest {

    @Test
    @DisplayName("평가 모델에 보내는 JSON schema의 근거·인용·이유에 작성 설명이 담긴다")
    void verdictDescriptions() {
        JsonNode properties = JsonMapper.builder().build()
                .readTree(new BeanOutputConverter<>(LlmEvaluationResult.class).getJsonSchema())
                .path("properties");

        for (String verdict : new String[]{"required", "disqualifying"}) {
            JsonNode fields = properties.path(verdict).path("properties");
            assertThat(fields.path("reason").path("description").asString("")).contains("빈 문자열 금지");
        }
        assertThat(properties.path("disqualifying").path("properties").path("quote").path("description").asString(""))
                .contains("답안 문장");

        JsonNode evidences = properties.path("required").path("properties").path("evidences");
        assertThat(evidences.path("type").asString("")).isEqualTo("array");
        JsonNode item = evidences.path("items");
        assertThat(item.path("properties").path("point").path("description").asString("")).contains("조건");
        assertThat(item.path("properties").path("quote").path("description").asString("")).contains("답안 문장");
        // OpenAI 구조화 출력은 안쪽 객체도 모든 필드가 required이고 추가 필드를 막아야 받아 준다.
        assertThat(item.path("required").toString()).contains("point", "quote");
        assertThat(item.path("additionalProperties").asBoolean(true)).isFalse();
    }
}
