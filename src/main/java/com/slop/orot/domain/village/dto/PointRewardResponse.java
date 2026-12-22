package com.slop.orot.domain.village.dto;

/**
 * 풀이를 통과해 받은 포인트. 이 포인트로 레벨이 오르지 않았으면 levelUp이 null이다.
 */
public record PointRewardResponse(
        int point,
        LevelUpResponse levelUp
) {
}
