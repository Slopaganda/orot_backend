package com.slop.orot.domain.practice.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PracticeTextMatcherTest {

    @Test
    @DisplayName("containsWholeValue는 더 긴 시각이나 날짜의 일부를 값으로 보지 않고, containsValue는 본다")
    void containsWholeValue() {
        assertThat(PracticeTextMatcher.containsWholeValue("14:02", "장애 시작 14:02 기록")).isTrue();
        assertThat(PracticeTextMatcher.containsWholeValue("14:02", "장애 시작 14:02:05 기록")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("12", "점검일 2026-03-12")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("2026-03-12", "점검일 2026-03-12 09:00")).isTrue();
        assertThat(PracticeTextMatcher.containsWholeValue("45,000", "전월 대비 차이: -45000원")).isTrue();
        assertThat(PracticeTextMatcher.containsWholeValue("37", "이탈률 37%")).isTrue();

        // 채점은 답안을 너그럽게 본다. 답안에 "14:02:05"라고 써도 정답 "14:02"를 맞힌 것이다.
        assertThat(PracticeTextMatcher.containsValue("14:02", "장애는 14:02:05에 시작했습니다")).isTrue();
    }

    @Test
    @DisplayName("containsWholeValue는 붙여 쓴 빼기 식의 숫자를 값으로 보고, 날짜나 범위의 일부는 보지 않는다")
    void containsWholeValue_subtraction() {
        assertThat(PracticeTextMatcher.containsWholeValue("35", "차감: 70-35")).isTrue();
        assertThat(PracticeTextMatcher.containsWholeValue("70", "차감: 70-35")).isTrue();
        assertThat(PracticeTextMatcher.containsWholeValue("10,000", "실결제액 150,000-10,000원.")).isTrue();
        assertThat(PracticeTextMatcher.containsWholeValue("70-35", "차감: 70-35")).isTrue();
        // 더 긴 숫자의 일부는 여전히 값이 아니다.
        assertThat(PracticeTextMatcher.containsWholeValue("3", "차감: 70-35")).isFalse();

        // 연-월-일, 연-월, 월-일, 범위, 코드, 전화번호
        assertThat(PracticeTextMatcher.containsWholeValue("12", "점검일 2026-03-12")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("11", "2024-11 매출")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("11", "12-11 배포")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("20", "대기 10-20명")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("35", "주문 ORD-70-35")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("35", "문의 070-35")).isFalse();
    }

    @Test
    @DisplayName("containsWholeValue는 지수로 쓴 숫자의 일부를 값으로 보지 않는다")
    void containsWholeValue_exponent() {
        assertThat(PracticeTextMatcher.containsWholeValue("3", "오류율 1e-3%")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("1", "오류율 1e-3%")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("3", "오류율 1e-3%, 재시도 3회")).isTrue();
    }

    @Test
    @DisplayName("containsWholeValue는 자릿수 쉼표가 있는 지수 숫자의 일부도 값으로 보지 않는다")
    void containsWholeValue_exponentWithDigitGrouping() {
        assertThat(PracticeTextMatcher.containsWholeValue("1", "변화율은 1,000e-3%이다")).isFalse();
        assertThat(PracticeTextMatcher.containsWholeValue("1", "단위는 V1,000e-3이다")).isFalse();
    }
}
