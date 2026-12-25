package com.slop.orot.domain.user.dto;

import java.util.List;

public record EmailTransferListResponse(
        List<EmailTransferResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
