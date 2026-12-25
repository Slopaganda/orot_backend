package com.slop.orot.domain.headhunt.dto;

import java.util.List;

/**
 * 기업이 보낸 제안 목록.
 */
public record SentOfferListResponse(
        OfferCounts counts,
        List<SentOfferResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
