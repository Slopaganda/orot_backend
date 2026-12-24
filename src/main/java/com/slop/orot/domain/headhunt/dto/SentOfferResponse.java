package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.EmploymentType;
import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.entity.OfferStatus;

import java.time.LocalDateTime;

/**
 * 기업이 보낸 제안 한 건.
 *
 * @param nickname 연락처를 가린 닉네임
 * @param email    구직자가 수락할 때 전달한 이메일. 수락하지 않았으면 null
 */
public record SentOfferResponse(
        Long offerId,
        Long userId,
        String nickname,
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

    public static SentOfferResponse of(HeadhuntOffer offer, String nickname, LocalDateTime now) {
        return new SentOfferResponse(offer.getOfferId(), offer.getUser().getUserId(), nickname,
                offer.getPositionName(), offer.getField().getFieldName(), offer.getEmploymentType(),
                offer.getLocation(), offer.getMessage(), offer.statusAt(now), offer.getProvidedEmail(),
                offer.getCreatedAt(), offer.getExpiresAt(), offer.getRespondedAt());
    }
}
