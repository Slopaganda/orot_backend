package com.slop.orot.domain.village.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class VillageLevelTest {

    @ParameterizedTest
    @DisplayName("받은 포인트가 기준에 닿는 순간 레벨이 오르고 땅이 넓어진다")
    @CsvSource({"0,0,5", "99,0,5", "100,1,5", "599,1,5", "600,2,7", "1499,2,7", "1500,3,10", "2999,3,10",
            "3000,4,14", "99999,4,14"})
    void of(int totalPoint, int level, int landSize) {
        VillageLevel villageLevel = VillageLevel.of(totalPoint);

        assertThat(villageLevel.getNumber()).isEqualTo(level);
        assertThat(villageLevel.getLandSize()).isEqualTo(landSize);
    }

    @Test
    @DisplayName("칭호는 분야 이름 뒤에 붙고, 레벨 0은 칭호가 없다")
    void titleOf() {
        assertThat(VillageLevel.LEVEL_0.titleOf("백엔드")).isNull();
        assertThat(VillageLevel.LEVEL_1.titleOf("백엔드")).isEqualTo("백엔드 희망자");
        assertThat(VillageLevel.LEVEL_4.titleOf("백엔드")).isEqualTo("백엔드 신");
    }

    @Test
    @DisplayName("가장 높은 레벨은 다음 레벨이 없다")
    void next() {
        assertThat(VillageLevel.LEVEL_0.next()).isEqualTo(VillageLevel.LEVEL_1);
        assertThat(VillageLevel.LEVEL_4.next()).isNull();
    }
}
