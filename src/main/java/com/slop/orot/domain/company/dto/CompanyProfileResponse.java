package com.slop.orot.domain.company.dto;

import com.slop.orot.domain.company.entity.Company;

import java.time.LocalDateTime;

/**
 * 기업이 자기 정보를 조회하거나 저장했을 때 받는 응답.
 * 가입 일시와 마지막 저장 시각을 회원에서 읽으므로 트랜잭션 안에서 만든다.
 * processedReason은 관리자가 남긴 승인·반려 사유다. 반려된 기업이 이유를 보고 고칠 수 있도록 내려주고,
 * 사유가 없거나 재신청해서 비워졌으면 null이다.
 */
public record CompanyProfileResponse(
        String companyName,
        String businessNumber,
        LocalDateTime joinedAt,
        LocalDateTime updatedAt,
        String industry,
        String introduction,
        String imageUrl,
        VerificationStatus verificationStatus,
        String processedReason
) {

    public static CompanyProfileResponse from(Company company) {
        return new CompanyProfileResponse(
                company.getCompanyName(),
                company.getBusinessNumber(),
                company.getMember().getCreatedAt(),
                company.getMember().getUpdatedAt(),
                company.getIndustry(),
                company.getIntroduction(),
                company.getImageUrl(),
                VerificationStatus.from(company),
                company.getProcessedReason());
    }
}
