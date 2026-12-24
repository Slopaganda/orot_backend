package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.EmploymentType;
import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.entity.OfferStatus;
import com.slop.orot.domain.headhunt.repository.SolutionRow;
import com.slop.orot.domain.practice.entity.Difficulty;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 인재 상세. 지금 기업에 보이는 풀이와 우리 기업이 이 인재에게 보낸 제안만 담는다.
 */
public record TalentDetailResponse(
        Long userId,
        String nickname,
        List<String> fieldNames,
        int practiceCount,
        Integer averageScore,
        int submissionCount,
        LocalDateTime lastPassedAt,
        List<Practice> practices,
        List<Submission> submissions,
        List<Offer> offers
) {

    public record Practice(
            Long solutionId,
            String title,
            List<String> fieldNames,
            Difficulty difficulty,
            Integer totalScore,
            LocalDateTime submittedAt
    ) {

        public static Practice from(SolutionRow row) {
            return new Practice(row.solutionId(), row.title(), row.fieldNames(), row.difficulty(),
                    row.totalScore(), row.submittedAt());
        }
    }

    public record Submission(
            Long solutionId,
            String title,
            List<String> fieldNames,
            String companyName,
            LocalDateTime submittedAt
    ) {

        public static Submission from(SolutionRow row) {
            return new Submission(row.solutionId(), row.title(), row.fieldNames(), row.companyName(),
                    row.submittedAt());
        }
    }

    public record Offer(
            Long offerId,
            String positionName,
            EmploymentType employmentType,
            OfferStatus status,
            LocalDateTime createdAt,
            LocalDateTime expiresAt
    ) {

        public static Offer of(HeadhuntOffer offer, LocalDateTime now) {
            return new Offer(offer.getOfferId(), offer.getPositionName(), offer.getEmploymentType(),
                    offer.statusAt(now), offer.getCreatedAt(), offer.getExpiresAt());
        }
    }
}
