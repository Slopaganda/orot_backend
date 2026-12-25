package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.OfferStatus;

import java.util.Map;

/**
 * 상태별 제안 수. 고른 상태와 관계없이 모든 제안을 센 값이다.
 */
public record OfferCounts(long all, long pending, long accepted, long rejected, long canceled, long expired) {

    // 제안이 하나도 없는 상태는 맵에 없으므로 0으로 센다.
    public static OfferCounts from(Map<OfferStatus, Long> countByStatus) {
        return new OfferCounts(
                countByStatus.values().stream().mapToLong(Long::longValue).sum(),
                countByStatus.getOrDefault(OfferStatus.PENDING, 0L),
                countByStatus.getOrDefault(OfferStatus.ACCEPTED, 0L),
                countByStatus.getOrDefault(OfferStatus.REJECTED, 0L),
                countByStatus.getOrDefault(OfferStatus.CANCELED, 0L),
                countByStatus.getOrDefault(OfferStatus.EXPIRED, 0L));
    }
}
