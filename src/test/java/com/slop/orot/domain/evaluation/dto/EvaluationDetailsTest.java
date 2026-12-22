package com.slop.orot.domain.evaluation.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationDetailsTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("근거 여러 개를 저장한 뒤 그대로 읽는다")
    void roundTrip() {
        EvaluationDetails details = EvaluationDetails.ofVerdicts(
                new RequiredVerdict(true, List.of(new RequiredEvidence("원인", "인덱스가 없다"),
                        new RequiredEvidence("해결", "인덱스를 추가한다")), "이유"),
                new DisqualifyingVerdict(false, "", "해당 없음"));

        assertThat(jsonMapper.readValue(jsonMapper.writeValueAsString(details), EvaluationDetails.class))
                .isEqualTo(details);
    }

    @Test
    @DisplayName("quote 하나로 저장된 예전 평가도 오류 없이 읽고 근거는 빈 목록으로 둔다")
    void readOldShape() {
        EvaluationDetails details = jsonMapper.readValue("""
                {"required": {"met": true, "quote": "인덱스가 없다", "reason": "이유"},
                 "disqualifying": {"triggered": false, "quote": "", "reason": "해당 없음"}}
                """, EvaluationDetails.class);

        assertThat(details.required()).isEqualTo(new RequiredVerdict(true, List.of(), "이유"));
    }
}
