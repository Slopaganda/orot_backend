package com.slop.orot.domain.village.dto;

import java.util.List;

/**
 * 상점 아이템 목록 응답. 탭마다 아이템을 묶어서 돌려준다.
 */
public record ItemListResponse(
        List<ItemTabResponse> tabs
) {
}
