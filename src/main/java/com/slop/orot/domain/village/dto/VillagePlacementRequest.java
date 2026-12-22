package com.slop.orot.domain.village.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 아이템 하나의 자리와 방향. 보관함에 넣으려면 x, y를 모두 null로 보낸다.
 */
public record VillagePlacementRequest(

        @NotNull(message = "아이템 ID를 보내 주세요.")
        Long villageItemId,

        Integer x,

        Integer y,

        @NotNull(message = "아이템의 방향을 보내 주세요.")
        Integer direction
) {
}
