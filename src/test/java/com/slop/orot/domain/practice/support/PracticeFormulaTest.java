package com.slop.orot.domain.practice.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PracticeFormulaTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "250 / 5000 * 100 = 5",
            "130,000 * 60% = 78,000",
            "150,000 - 10,000 != 130,000",
            "130,000 * 60% != 72,000",
            "84 < 200",
            "200 > 84",
            "(3 + 2) * 4 >= 20",
            "100 / 3 = 33.3",
            "100 ÷ 4 × 2 = 50",
            "150,000원 - 10,000원 = 140,000원",
            "-5 + 10 = 5"
    })
    @DisplayName("관계가 맞는 계산식은 holds가 true")
    void holds_true(String line) {
        assertThat(PracticeFormula.parse(line).holds()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "250 / 5000 * 100 = 2",
            "150,000 - 10,000 = 130,000",
            "130,000 * 60% != 78,000",
            "84 > 200",
            "100 / 3 = 33.4",
            "20 > 20"
    })
    @DisplayName("관계가 틀린 계산식은 holds가 false")
    void holds_false(String line) {
        assertThat(PracticeFormula.parse(line).holds()).isFalse();
    }

    @Test
    @DisplayName("계산식에 쓰인 숫자를 적힌 그대로 모은다")
    void numbers() {
        PracticeFormula formula = PracticeFormula.parse("130,000 * 60% != 72,000");

        assertThat(formula.numbers()).containsExactly("130,000", "60", "72,000");
        assertThat(formula.relation()).isEqualTo("!=");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "250 / 5000 * 100",
            "a + b = 3",
            "1 = 1 = 1",
            "10 / 0 = 1",
            "(1 + 2 = 3",
            "실패율 = 5"
    })
    @DisplayName("읽을 수 없는 계산식은 IllegalArgumentException")
    void parse_invalid(String line) {
        assertThatThrownBy(() -> PracticeFormula.parse(line))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
