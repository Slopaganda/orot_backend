package com.slop.orot.domain.village.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 상점의 탭. 적힌 순서대로 화면에 보인다.
 */
@Getter
@RequiredArgsConstructor
public enum ItemTab {

    BUILDING("건물"),
    SHOP("가게"),
    NATURE("자연"),
    PROP("소품"),
    ROAD("길"),
    LANDMARK("명소");

    // 화면에 보이는 탭 이름
    private final String tabName;
}
