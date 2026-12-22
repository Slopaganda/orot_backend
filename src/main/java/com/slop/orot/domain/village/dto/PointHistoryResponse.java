package com.slop.orot.domain.village.dto;

import java.util.List;

/**
 * 포인트 내역 한 페이지.
 */
public record PointHistoryResponse(
        List<PointRecordResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
