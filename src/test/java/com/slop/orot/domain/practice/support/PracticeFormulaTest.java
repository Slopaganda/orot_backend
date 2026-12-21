package com.slop.orot.domain.practice.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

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
        // 길이 제한(500자) 안에서도 50겹을 넘으면 거절한다.
        assertThatThrownBy(() -> PracticeFormula.parse("(".repeat(60) + "1" + ")".repeat(60) + " = 1"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("겹을 넘습니다");
        assertThatThrownBy(() -> PracticeFormula.parse("-".repeat(60) + "(1) = 1"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("겹을 넘습니다");
    }

    @Test
    @DisplayName("한 줄이 500자를 넘는 계산식은 거절한다")
    void parse_tooLong() {
        String longSum = "1 + ".repeat(200) + "1 = 201";

        assertThatThrownBy(() -> PracticeFormula.parse(longSum))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("500자를 넘습니다");
        assertThat(PracticeFormula.parse("1 + ".repeat(100) + "1 = 101").holds()).isTrue();
    }

    @Test
    @DisplayName("덧셈·뺄셈만 한 결과는 정확히 같아야 하고, 곱하거나 나눈 결과는 반올림해서 적을 수 있다")
    void holds_roundingNeedsMultiplicationOrDivision() {
        assertThat(List.of("1.4 + 1.4 = 3", "38.2 + 41.5 = 80", "50% + 25.5% = 76%", "3 = 1.4 + 1.4"))
                .noneMatch(line -> PracticeFormula.parse(line).holds());
        assertThat(List.of("1.4 + 1.4 = 2.8", "50% + 25.5% = 75.5%", "12,345 * 3.3% = 407", "333 * 1.15 = 383", "100 / 3 = 33.3"))
                .allMatch(line -> PracticeFormula.parse(line).holds());
    }

    @Test
    @DisplayName("덧셈·뺄셈·곱셈은 자릿수를 끊지 않고 계산한다")
    void holds_exactArithmetic() {
        assertThat(List.of(
                "10000000000000000 + 1 = 10000000000000000",
                "10000000000000001 - 1 = 10000000000000001",
                "10000000000000001 / 1 = 10000000000000000"))
                .noneMatch(line -> PracticeFormula.parse(line).holds());
        assertThat(List.of(
                "9999999999999999 + 1 = 10000000000000000",
                "123456789 * 1000000001 = 123456789123456789"))
                .allMatch(line -> PracticeFormula.parse(line).holds());
    }

    @Test
    @DisplayName("나눗셈이 남긴 오차만큼 가까운 두 값은 크기 비교에서 같은 값으로 본다")
    void holds_orderIgnoresDivisionNoise() {
        assertThat(List.of("1 / 3 * 3 < 1", "1 / 3 * 3 > 1"))
                .noneMatch(line -> PracticeFormula.parse(line).holds());
        // 반올림한 값과의 차이는 오차가 아니라 실제 차이다.
        assertThat(List.of("1 / 3 * 3 >= 1", "1 / 3 * 3 <= 1", "2 / 3 > 0.66", "2 / 3 < 0.67"))
                .allMatch(line -> PracticeFormula.parse(line).holds());
        // 값이 커도 1 차이는 오차가 아니다.
        assertThat(PracticeFormula.parse("2,000,000,000 / 2 + 1 <= 1,000,000,000").holds()).isFalse();
        assertThat(PracticeFormula.parse("2,000,000,000 / 2 + 1 > 1,000,000,000").holds()).isTrue();
    }

    @Test
    @DisplayName("정확히 반인 값은 올려서 적은 숫자만 맞는 식으로 본다")
    void holds_roundsHalfUp() {
        assertThat(List.of("1 / 8 = 13%", "1 / 8 = 12.5%", "5 / 2 = 3", "-5 / 2 = -3", "3 = 5 / 2", "0.5 * 5 = 3",
                "1 / 3 * 3 / 2 = 1", "1 / 8 != 12%"))
                .allMatch(line -> PracticeFormula.parse(line).holds());
        assertThat(List.of("1 / 8 = 12%", "5 / 2 = 2", "-5 / 2 = -2", "2 = 5 / 2", "1 / 8 != 13%"))
                .noneMatch(line -> PracticeFormula.parse(line).holds());
    }

    @Test
    @DisplayName("나눗셈이 있어도 양쪽이 모두 계산식이면 정확히 같아야 한다")
    void holds_exactDivision() {
        assertThat(List.of("1 / 1 = 1 + 0.0000000000000001", "1 / 3 * 3 = 1 + 0.0000000000000001",
                "1 / 1 >= 1 + 0.0000000000000001"))
                .noneMatch(line -> PracticeFormula.parse(line).holds());
        assertThat(List.of("1 / 1 = 1 + 0", "1 / 3 + 1 / 6 = 1 / 2", "1 / 3 * 3 = 2 - 1",
                "1 / 1 < 1 + 0.0000000000000001"))
                .allMatch(line -> PracticeFormula.parse(line).holds());
    }

    @Test
    @DisplayName("숫자 하나만 감싼 괄호는 없는 것처럼 읽고, 계산이 든 괄호 안의 숫자는 환산 숫자로 보지 않는다")
    void numbers_parenthesizedLiteral() {
        assertThat(PracticeFormula.parse("120,000 / ((1,000)) = 120").leftNumbers())
                .extracting(PracticeFormula.Literal::scaling).containsExactly(true, true);
        assertThat(PracticeFormula.parse("120,000 / (500 + 500) = 120").leftNumbers())
                .extracting(PracticeFormula.Literal::scaling).containsExactly(true, false, false);

        PracticeFormula.Literal percent = PracticeFormula.parse("1 / 3 = (33.3)%").rightNumbers().get(0);
        assertThat(percent.text()).isEqualTo("33.3%");
        assertThat(percent.value()).isEqualByComparingTo("0.333");
        // 이미 %가 붙은 숫자의 괄호 뒤에 %를 또 붙이면 100분의 1의 100분의 1이다. 숫자 하나의 %로 합치지 않는다.
        assertThat(PracticeFormula.parse("(50%)% = 0.005").holds()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "200,000 -\n20,000 = 180,000",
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
