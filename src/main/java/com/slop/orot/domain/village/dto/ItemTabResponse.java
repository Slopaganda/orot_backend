package com.slop.orot.domain.village.dto;

import com.slop.orot.domain.village.entity.ItemTab;

import java.util.List;

/**
 * 상점의 탭 하나와 그 탭에서 파는 아이템.
 */
public record ItemTabResponse(
        ItemTab tab,
        String tabName,
        List<ItemResponse> items
) {
}
