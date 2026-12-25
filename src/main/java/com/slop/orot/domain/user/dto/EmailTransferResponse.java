package com.slop.orot.domain.user.dto;

import com.slop.orot.domain.user.repository.EmailTransferRow;

import java.time.LocalDateTime;

// offerId는 포지션 제안일 때만, submissionId는 실무 문제일 때만 값이 있다
public record EmailTransferResponse(
        EmailTransferType type,
        String companyName,
        String title,
        LocalDateTime sentAt,
        Long offerId,
        Long submissionId
) {
    public static EmailTransferResponse from(EmailTransferRow row) {
        return new EmailTransferResponse(
                EmailTransferType.valueOf(row.getType()),
                row.getCompanyName(),
                row.getTitle(),
                row.getSentAt(),
                row.getOfferId(),
                row.getSubmissionId());
    }
}
