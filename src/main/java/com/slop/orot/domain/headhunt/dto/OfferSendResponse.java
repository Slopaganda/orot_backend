package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.entity.OfferStatus;

import java.time.LocalDateTime;

/**
 * 보낸 제안. expiresAt까지 답이 없으면 만료된다.
 */
public record OfferSendResponse(
        Long offerId,
        OfferStatus status,
        LocalDateTime createdAt,
        LocalDateTime expiresAt
) {

    public static OfferSendResponse from(HeadhuntOffer offer) {
        return new OfferSendResponse(offer.getOfferId(), offer.getStatus(), offer.getCreatedAt(), offer.getExpiresAt());
    }
}
