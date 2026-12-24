package com.slop.orot.domain.village.dto;

import java.util.List;

/**
 * 마을 응답. 조회, 구매, 배치 저장, 비공개 설정이 모두 이 모양으로 돌려준다.
 * 레벨 0이면 title이, 가장 높은 레벨이면 nextLevelPoint와 pointToNextLevel이 null이다.
 */
public record VillageResponse(
        int version,
        int level,
        String title,
        int totalPoint,
        Integer nextLevelPoint,
        Integer pointToNextLevel,
        int balance,
        int landSize,
        boolean isPrivate,
        List<FieldPoint> fields,
        List<VillageItemResponse> items
) {
}
