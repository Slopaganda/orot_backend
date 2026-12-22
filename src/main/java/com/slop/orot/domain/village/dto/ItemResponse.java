package com.slop.orot.domain.village.dto;

import com.slop.orot.domain.village.entity.Item;

/**
 * 상점에 보이는 아이템 하나.
 */
public record ItemResponse(
        Long itemId,
        String name,
        String description,
        int price,
        String modelName
) {

    public static ItemResponse from(Item item) {
        return new ItemResponse(
                item.getItemId(),
                item.getName(),
                item.getDescription(),
                item.getPrice(),
                item.getModelName());
    }
}
