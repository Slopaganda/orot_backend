package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.EmploymentType;
import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.entity.OfferStatus;

import java.time.LocalDateTime;

/**
 * 구직자가 받은 제안 한 건.
 *
 * @param email       수락할 때 기업에 전달한 내 이메일. 수락하지 않았으면 null
 * @param respondedAt 수락하거나 거절한 시각. 취소와 만료는 null
 */
public record ReceivedOfferResponse(
        Long offerId,
        String companyName,
        String positionName,
        String fieldName,
        EmploymentType employmentType,
        String location,
        String message,
        OfferStatus status,
        String email,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        LocalDateTime respondedAt
) {

    public static ReceivedOfferResponse of(HeadhuntOffer offer, LocalDateTime now) {
        return new ReceivedOfferResponse(offer.getOfferId(), offer.getCompany().getCompanyName(),
                offer.getPositionName(), offer.getField().getFieldName(), offer.getEmploymentType(),
                offer.getLocation(), offer.getMessage(), offer.statusAt(now), offer.getProvidedEmail(),
                offer.getCreatedAt(), offer.getExpiresAt(), offer.getRespondedAt());
    }
}
