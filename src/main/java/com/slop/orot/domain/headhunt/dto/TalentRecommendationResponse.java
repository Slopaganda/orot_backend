package com.slop.orot.domain.headhunt.dto;

import java.util.List;

/**
 * 추천 인재. 기업이 낸 문제가 없어 분야를 정하지 못하면 fieldId와 fieldName은 null이고 items는 비어 있다.
 */
public record TalentRecommendationResponse(
        Long fieldId,
        String fieldName,
        List<Item> items
) {

    public record Item(
            Long userId,
            String nickname,
            int practiceCount,
            Integer averageScore,
            int submissionCount
    ) {
    }
}
