package com.slop.orot.domain.admin.dto;

import com.slop.orot.domain.company.dto.VerificationStatus;
import com.slop.orot.domain.company.entity.Company;

import java.time.LocalDateTime;

public record AdminCompanyResponse(
        Long companyId,
        String companyName,
        String businessNumber,
        String email,
        String industry,
        String introduction,
        String imageUrl,
        VerificationStatus verificationStatus,
        LocalDateTime requestedAt,
        LocalDateTime processedAt,
        String reason
) {
    public static AdminCompanyResponse from(Company company) {
        return new AdminCompanyResponse(
                company.getCompanyId(),
                company.getCompanyName(),
                company.getBusinessNumber(),
                company.getMember().getEmail(),
                company.getIndustry(),
                company.getIntroduction(),
                company.getImageUrl(),
                VerificationStatus.from(company),
                company.getMember().getUpdatedAt(),
                company.getProcessedAt(),
                company.getProcessedReason());
    }
}
