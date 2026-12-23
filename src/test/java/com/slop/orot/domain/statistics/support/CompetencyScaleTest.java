package com.slop.orot.domain.statistics.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class CompetencyScaleTest {

    @ParameterizedTest
    @CsvSource({"0,1", "999,1", "1000,2", "1999,2", "2000,3", "2999,3", "3000,4",
            "3999,4", "4000,5", "4999,5", "5000,6", "5999,6", "6000,7", "7499,7",
            "7500,8", "8999,8", "9000,9", "9999,9", "10000,10", "12000,10"})
    void 내부_정수_경계로_레벨을_계산한다(int score, int expectedLevel) {
        assertThat(CompetencyScale.level(score, true)).isEqualTo(expectedLevel);
    }

    @Test
    void 미평가는_Lv0이고_정상_미통과는_Lv1이다() {
        assertThat(CompetencyScale.level(0, false)).isZero();
        assertThat(CompetencyScale.level(0, true)).isEqualTo(1);
    }

    @Test
    void 표시점수는_소수점을_유지하고_100으로_제한한다() {
        assertThat(CompetencyScale.displayScore(6480)).isEqualTo(64.8);
        assertThat(CompetencyScale.displayScore(150)).isEqualTo(1.5);
        assertThat(CompetencyScale.displayScore(11000)).isEqualTo(100);
    }

    @Test
    void 다음_레벨과_필요점수를_계산하고_최고레벨은_다음_목표가_없다() {
        assertThat(CompetencyScale.nextLevel(6480, true)).isEqualTo(8);
        assertThat(CompetencyScale.nextLevelScore(6480, true)).isEqualTo(75);
        assertThat(CompetencyScale.remainingScore(6480, true)).isEqualTo(10.2);
        assertThat(CompetencyScale.nextLevel(10000, true)).isNull();
        assertThat(CompetencyScale.nextLevelScore(10000, true)).isNull();
        assertThat(CompetencyScale.remainingScore(10000, true)).isZero();
    }
}
