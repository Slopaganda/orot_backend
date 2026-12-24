package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.OfferStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 제안 목록 조회 조건. 모두 선택이고, status를 비우면 모든 상태를 준다.
 */
public record OfferListRequest(
        OfferStatus status,

        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        @Max(value = 1_000_000, message = "페이지 번호가 너무 큽니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}
