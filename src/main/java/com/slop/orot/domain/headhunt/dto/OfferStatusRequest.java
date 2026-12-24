package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.OfferStatus;
import jakarta.validation.constraints.NotNull;

/**
 * 제안의 상태 변경 요청. 구직자는 ACCEPTED나 REJECTED, 기업은 CANCELED만 보낼 수 있다.
 */
public record OfferStatusRequest(

        @NotNull(message = "바꿀 상태를 보내 주세요.")
        OfferStatus status
) {
}
