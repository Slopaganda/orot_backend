package com.slop.orot.domain.village.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 마을 레벨. 지금까지 받은 포인트로 정하고, 레벨이 오르면 땅이 넓어진다.
 */
@Getter
@RequiredArgsConstructor
public enum VillageLevel {

    LEVEL_0(0, null, 5),
    LEVEL_1(100, "희망자", 5),
    LEVEL_2(600, "주니어", 7),
    LEVEL_3(1500, "시니어", 10),
    LEVEL_4(3000, "신", 14);

    // 이 레벨이 되는 데 필요한 포인트
    private final int requiredPoint;
    // 칭호에서 분야 이름 뒤에 붙는 말. 레벨 0은 칭호가 없다
    private final String titleSuffix;
    // 땅 한 변의 칸 수
    private final int landSize;

    // 받은 포인트로 갈 수 있는 가장 높은 레벨을 찾는다
    public static VillageLevel of(int totalPoint) {
        VillageLevel reached = LEVEL_0;
        for (VillageLevel level : values()) {
            if (totalPoint >= level.requiredPoint) {
                reached = level;
            }
        }
        return reached;
    }

    // 화면에 보이는 레벨 숫자(0~4)
    public int getNumber() {
        return ordinal();
    }

    // 다음 레벨. 가장 높은 레벨이면 null
    public VillageLevel next() {
        return this == LEVEL_4 ? null : values()[ordinal() + 1];
    }

    // 포인트를 가장 많이 받은 분야로 칭호를 만든다. 레벨 0이면 null
    public String titleOf(String fieldName) {
        return titleSuffix == null ? null : fieldName + " " + titleSuffix;
    }
}
