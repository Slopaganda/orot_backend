package com.slop.orot.domain.village.dto;

import java.util.List;

/**
 * 구경하는 마을 응답. 포인트와 보관함에 있는 아이템은 담지 않는다.
 * 레벨 0이면 title이 null이고, fieldNames는 주민을 보여 줄 분야로 포인트를 받은 분야만 담는다.
 */
public record VillageVisitResponse(
        String nickname,
        int level,
        String title,
        int landSize,
        List<String> fieldNames,
        List<VillageItemResponse> items
) {
}
