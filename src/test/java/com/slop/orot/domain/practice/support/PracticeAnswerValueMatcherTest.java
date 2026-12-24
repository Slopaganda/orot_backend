package com.slop.orot.domain.practice.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class PracticeAnswerValueMatcherTest {

    @ParameterizedTest(name = "{0} = {1}")
    @DisplayName("표기만 다른 같은 값은 찾은 것으로 본다")
    @CsvSource(delimiter = '|', textBlock = """
            40,000      | 40000원이 더 나왔다
            40000       | 40,000원이 더 나왔다
            40,000      | 차이는 4만원이다
            40,000      | 차이는 4만 원이다
            40,000      | 4만 3개월 동안 나왔다
            45,000      | 4만 5천 원이다
            45,000      | 4만5천원
            45,000      | 4만 5,000원이다
            45,000      | 4.5만 원이다
            12,000      | 1만2천 건
            3,000       | 3천 건이다
            500         | 5백 건이다
            50,000,000  | 5천만 원
            12,000,000  | 1천2백만 원
            184,500,000 | 1억 8,450만 원
            931,000,000 | 9억 3100만원이다
            3000        | 제한을 3000만 바꾸면 된다
            40          | 스레드를 40만 개선하면 된다
            45,000      | '4만  5천 원이다'
            1,230       | 1천 2백 30원이다
            17.5        | 비율은 17.50이다
            17.50       | 비율은 17.5이다
            17.50       | 비율은 17.50이다
            100%        | 100 %다
            50%         | 50퍼센트로 줄었다
            50%         | 50프로로 줄었다
            06:00       | 오전 6시에 시작했다
            06:00       | 새벽 6시부터다
            06:00       | 6:00 AM
            06:00       | 06:00:30에 시작했다
            06:30       | 6시 반에 시작했다
            19:07       | 오후 7시 7분이다
            19:07       | 19시 07분이다
            19:07       | 7:07 PM
            02:11:22    | 2시 11분 22초
            2026-06-15  | 2026년 6월 15일이다
            2026-06-15  | 2026.06.15에 바뀌었다
            2026-06-15  | 6월 15일에 바뀌었다
            2.4.1       | v2.4.1부터다
            3200ms      | 평균 3,200ms다
            """)
    void contains_sameValue(String expectedValue, String answer) {
        assertThat(PracticeAnswerValueMatcher.contains(expectedValue, answer)).isTrue();
    }

    @ParameterizedTest(name = "{0} ≠ {1}")
    @DisplayName("비슷해 보여도 다른 값은 찾은 것으로 보지 않는다")
    @CsvSource(delimiter = '|', textBlock = """
            40,000     | 4천 원이다
            40,000     | '4만  5천 원이다'
            1,200      | 1천 2백 30원이다
            2026-06-15 | '2025년    6월 15일이다'
            40,000     | 40만 원이다
            40,000     | 14만 원이다
            40,000     | 4만 5천 원이다
            40,000     | 1억 4만 원이다
            40,000     | 0.4만 원이다
            40,000     | 400,000원이다
            4          | 4만 원이다
            40         | 40만 원이다
            3          | 3천 건이다
            5000       | 4만 5천 원이다
            80,000     | 3만 5만 두 번이다
            500        | 5백업을 돌린다
            17.5       | 17.05다
            17.5       | 117.50이다
            50%        | 50개 프로그램이다
            50%        | 150퍼센트다
            06:00      | 오후 6시에 시작했다
            06:00      | 오후 06:00에 시작했다
            06:00      | 6시간 걸렸다
            06:00      | 6시 반에 시작했다
            06:00      | 16:00에 시작했다
            19:07      | 7시 7분이다
            19:07      | 오전 7시 7분이다
            19:07      | 19:17이다
            02:11:22   | 2시 11분이다
            02:11:22   | 02:11:23이다
            2026-06-15 | 2025년 6월 15일이다
            2026-06-15 | 2026-06-16이다
            2.4.1      | 2.4.10이다
            2.4.1      | 12.4.1이다
            48         | 2일이다
            0.62       | 62%다
            """)
    void contains_differentValue(String expectedValue, String answer) {
        assertThat(PracticeAnswerValueMatcher.contains(expectedValue, answer)).isFalse();
    }

    @ParameterizedTest
    @DisplayName("정답 값이나 답안이 비었으면 찾은 것으로 보지 않는다")
    @CsvSource(value = {"NULL,답안", "' ',답안", "40,NULL", "40,''"}, nullValues = "NULL")
    void contains_blank(String expectedValue, String answer) {
        assertThat(PracticeAnswerValueMatcher.contains(expectedValue, answer)).isFalse();
    }
}
