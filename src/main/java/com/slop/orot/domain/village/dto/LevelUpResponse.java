package com.slop.orot.domain.village.dto;

/**
 * 새로 오른 레벨과 칭호, 넓어진 땅 한 변의 칸 수.
 */
public record LevelUpResponse(
        int level,
        String title,
        int landSize
) {
}
