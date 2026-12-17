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
}
