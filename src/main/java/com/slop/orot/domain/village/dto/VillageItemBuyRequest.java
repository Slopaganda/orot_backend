package com.slop.orot.domain.village.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 아이템 구매 요청. 가격은 받지 않고 서버가 상점에서 찾는다.
 */
public record VillageItemBuyRequest(

        @NotNull(message = "마을 버전을 보내 주세요.")
        Integer version,

        @NotNull(message = "살 아이템을 골라 주세요.")
        Long itemId,

        @NotNull(message = "놓을 칸을 골라 주세요.")
        Integer x,

        @NotNull(message = "놓을 칸을 골라 주세요.")
        Integer y
) {
}
