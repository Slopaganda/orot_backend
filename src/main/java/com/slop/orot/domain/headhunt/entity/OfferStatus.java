package com.slop.orot.domain.headhunt.entity;

/**
 * 포지션 제안의 상태.
 */
public enum OfferStatus {
    PENDING,    // 답변 대기
    ACCEPTED,   // 구직자가 수락
    REJECTED,   // 구직자가 거절
    CANCELED,   // 기업이 취소
    EXPIRED     // 7일 동안 답이 없어 만료
}
