package com.slop.orot.domain.evaluation.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.converter.BeanOutputConverter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class LlmEvaluationResultSchemaTest {

    @Test
    @DisplayName("평가 모델에 보내는 JSON schema의 quote·reason에 작성 설명이 담긴다")
    void verdictDescriptions() {
        JsonNode properties = JsonMapper.builder().build()
                .readTree(new BeanOutputConverter<>(LlmEvaluationResult.class).getJsonSchema())
                .path("properties");

        for (String verdict : new String[]{"required", "disqualifying"}) {
            JsonNode fields = properties.path(verdict).path("properties");
            assertThat(fields.path("quote").path("description").asString("")).contains("답안 문장");
            assertThat(fields.path("reason").path("description").asString("")).contains("빈 문자열 금지");
        }
    }
}
