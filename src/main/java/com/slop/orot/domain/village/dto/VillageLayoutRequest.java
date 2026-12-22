package com.slop.orot.domain.village.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 배치 저장 요청. 보관함에 있는 것까지 내 아이템을 모두 보낸다.
 */
public record VillageLayoutRequest(

        @NotNull(message = "마을 버전을 보내 주세요.")
        Integer version,

        @NotNull(message = "아이템 목록을 보내 주세요.")
        List<@NotNull(message = "아이템 목록에 빈 값이 있습니다.") @Valid VillagePlacementRequest> items
) {
}
