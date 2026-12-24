package com.slop.orot.domain.headhunt.dto;

/**
 * 내 포지션 제안 설정.
 *
 * @param visibleCount      지금 기업에 보이는 풀이 수. 제안 받기를 꺼도 켰을 때 보일 수를 센다
 * @param hiddenCount       내가 숨긴 풀이 수
 * @param pendingOfferCount 답변을 기다리는 제안 수. 기한이 지난 제안은 세지 않는다
 */
public record HeadhuntSettingResponse(
        boolean isOpen,
        String nickname,
        int visibleCount,
        int hiddenCount,
        long pendingOfferCount
) {
}
