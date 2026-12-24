package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.OfferStatus;

import java.util.List;
import java.util.Map;

/**
 * 구직자가 받은 제안 목록. counts는 고른 상태와 관계없이 모든 제안을 센 값이다.
 */
public record ReceivedOfferListResponse(
        Counts counts,
        List<ReceivedOfferResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public record Counts(long all, long pending, long accepted, long rejected, long canceled, long expired) {

        // 제안이 하나도 없는 상태는 맵에 없으므로 0으로 센다.
        public static Counts from(Map<OfferStatus, Long> countByStatus) {
            return new Counts(
                    countByStatus.values().stream().mapToLong(Long::longValue).sum(),
                    countByStatus.getOrDefault(OfferStatus.PENDING, 0L),
                    countByStatus.getOrDefault(OfferStatus.ACCEPTED, 0L),
                    countByStatus.getOrDefault(OfferStatus.REJECTED, 0L),
                    countByStatus.getOrDefault(OfferStatus.CANCELED, 0L),
                    countByStatus.getOrDefault(OfferStatus.EXPIRED, 0L));
        }
    }
}
