package com.slop.orot.domain.village.dto;

import com.slop.orot.domain.village.entity.ItemTab;
import com.slop.orot.domain.village.entity.VillageItem;

/**
 * 내가 가진 아이템 하나. 보관함에 있으면 x, y가 null이다.
 */
public record VillageItemResponse(
        Long villageItemId,
        Long itemId,
        String name,
        ItemTab tab,
        String modelName,
        Integer x,
        Integer y,
        int direction
) {

    public static VillageItemResponse from(VillageItem villageItem) {
        return new VillageItemResponse(
                villageItem.getVillageItemId(),
                villageItem.getItem().getItemId(),
                villageItem.getItem().getName(),
                villageItem.getItem().getTab(),
                villageItem.getItem().getModelName(),
                villageItem.getX(),
                villageItem.getY(),
                villageItem.getDirection());
    }
}
