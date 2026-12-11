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
            "-5 + 10 = 5",
            "1 / 3 = 33.3%",
            "(33.3) = 100 / 3",
            "1 / 3 = (33.3)%",
            "(100) = 100",
            "(3 + 2) * 4 = 15 + 5",
            "1 / 3 * 3 = 0.5 + 0.5"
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
            "20 > 20",
            "1000000000 = 1000000001",
            "(1000000000) = (1000000001)",
            "-(1000000000) = -(1000000001)",
            "(33.4) = 100 / 3",
            "1,000,000,000 + 1 = 500,000,000 * 2"
    })
    @DisplayName("관계가 틀린 계산식은 holds가 false")
    void holds_false(String line) {
        assertThat(PracticeFormula.parse(line).holds()).isFalse();
    }

    @Test
    @DisplayName("계산식에 쓰인 숫자를 적힌 그대로 모은다")
    void numbers() {
        PracticeFormula formula = PracticeFormula.parse("130,000 * 60% != 72,000");

        assertThat(formula.numbers()).extracting(PracticeFormula.Literal::text).containsExactly("130,000", "60%", "72,000");
        assertThat(formula.relation()).isEqualTo("!=");
    }

    @Test
    @DisplayName("숫자 바로 앞의 마이너스는 부호까지 모은다")
    void numbers_negative() {
        PracticeFormula formula = PracticeFormula.parse("-72,000 < 140,000 - (10,000)");

        assertThat(formula.leftNumbers()).extracting(PracticeFormula.Literal::text).containsExactly("-72,000");
        assertThat(formula.rightNumbers()).extracting(PracticeFormula.Literal::text).containsExactly("140,000", "10,000");
    }

    @Test
    @DisplayName("곱셈·나눗셈에 바로 쓴 숫자에만 환산 표시를 남긴다")
    void numbers_scaling() {
        PracticeFormula formula = PracticeFormula.parse("250 / 5000 * 100 + (3 * 2) = 11");

        assertThat(formula.numbers()).extracting(PracticeFormula.Literal::scaling)
                .containsExactly(true, true, true, true, true, false);
        assertThat(PracticeFormula.parse("1000 > 365").numbers()).noneMatch(PracticeFormula.Literal::scaling);
    }

    @ParameterizedTest
    @ValueSource(strings = {"10 / 3 <= 3", "100 / 3 <= 33.3", "100 / 3 < 33.3", "200 / 3 >= 66.7"})
    @DisplayName("크기 비교에는 반올림 차이를 허용하지 않는다")
    void holds_orderIsExact(String line) {
        assertThat(PracticeFormula.parse(line).holds()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"10 / 3 > 3", "100 / 3 > 33.3", "100 / 3 >= 33.3", "200 / 3 < 66.7"})
    @DisplayName("크기 비교는 계산한 값을 그대로 비교한다")
    void holds_orderTrue(String line) {
        assertThat(PracticeFormula.parse(line).holds()).isTrue();
    }

    @Test
    @DisplayName("괄호를 너무 깊게 겹쳐 쓰면 서버 오류 대신 읽을 수 없는 계산식으로 거절한다")
    void parse_tooDeep() {
        String deep = "(".repeat(10_000) + "1" + ")".repeat(10_000) + " = 1";
        String deepMinus = "-".repeat(10_000) + "(1) = 1";

        assertThatThrownBy(() -> PracticeFormula.parse(deep)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PracticeFormula.parse(deepMinus)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "250 / 5000 * 100",
            "a + b = 3",
            "1 = 1 = 1",
            "10 / 0 = 1",
            "(1 + 2 = 3",
            "실패율 = 5",
            "1ms2 = 12"
    })
    @DisplayName("읽을 수 없는 계산식은 IllegalArgumentException")
    void parse_invalid(String line) {
        assertThatThrownBy(() -> PracticeFormula.parse(line))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
