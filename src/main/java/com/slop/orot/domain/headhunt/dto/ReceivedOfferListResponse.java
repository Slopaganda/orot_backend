package com.slop.orot.domain.headhunt.dto;

import java.util.List;

/**
 * 구직자가 받은 제안 목록.
 */
public record ReceivedOfferListResponse(
        OfferCounts counts,
        List<ReceivedOfferResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
